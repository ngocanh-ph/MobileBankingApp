package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.domain.repository.AuthLockRepository;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Bản sao bộ đếm sai ở users/{uid}.failedAuthCount và lockedUntil, và khóa tài khoản (status LOCKED). Được gọi từ luồng
 * chính (màn nhập PIN) nên KHÔNG chờ mạng: {@link #read} trả giá trị đã nạp gần nhất (và làm mới ngầm cho lần sau), ghi và
 * khóa là ghi nền (Firestore xếp hàng khi mất mạng, thứ tự được giữ nên mỗi lần sai tăng đúng 1 như Rules v3 yêu cầu).
 * Lệnh ghi thất bại thì bộ đếm của máy vẫn thắng server (xem {@link AuthLockCache}); lỗi được ghi log MAV_LOCK.
 */
public final class FirestoreAuthLockRepository implements AuthLockRepository {

    /** Phần chạm Firestore, tách ra để test thay bằng bản giả (callback có thể chạy trễ, lỗi). */
    public interface Backend {
        void read(@NonNull String userId, @NonNull Consumer<LockoutPolicy.State> onSuccess,
                  @NonNull Consumer<Exception> onFailure);

        void write(@NonNull String userId, @NonNull LockoutPolicy.State state, @NonNull Runnable onSuccess,
                   @NonNull Consumer<Exception> onFailure);

        void lock(@NonNull String userId, @NonNull Runnable onSuccess, @NonNull Consumer<Exception> onFailure);
    }

    private final Backend backend;
    private final AuthLockCache cache = new AuthLockCache();

    public FirestoreAuthLockRepository(@NonNull FirebaseFirestore db) {
        this(new FirestoreBackend(db));
    }

    public FirestoreAuthLockRepository(@NonNull Backend backend) {
        this.backend = backend;
    }

    @Nullable
    @Override
    public LockoutPolicy.State read(@NonNull String userId) {
        refresh(userId);
        return cache.get(userId);
    }

    /** Nạp ngầm trạng thái từ server (cán bộ mở khóa sẽ có hiệu lực ở lần kiểm tra kế tiếp). */
    public void refresh(@NonNull String userId) {
        long ticket = cache.beginRead(userId);
        backend.read(userId, fromServer -> {
            boolean applied = cache.applyRead(userId, ticket, fromServer);
            MavLock.d("[firestore.read] failedAuthCount=" + fromServer.getFailedCount() + " lockedUntil="
                    + fromServer.getLockedUntil() + (applied ? " -> NHẬN vào bộ nhớ đệm"
                    : cache.isDiverged(userId) ? " -> BỎ (máy đang đi trước server vì lần ghi trước lỗi)"
                    : " -> BỎ (cũ hơn lần ghi của máy)"));
        }, e -> MavLock.d("[firestore.read] LỖI không đọc được bộ đếm: " + e));
    }

    @NonNull
    static LockoutPolicy.State parse(@NonNull DocumentSnapshot doc) {
        Map<String, Object> data = doc.getData();
        if (data == null) {
            return LockoutPolicy.State.none();
        }
        return new LockoutPolicy.State((int) FirestoreMappers.num(data, "failedAuthCount", 0),
                FirestoreMappers.instant(data.get("lockedUntil")));
    }

    @Override
    public void write(@NonNull String userId, @NonNull LockoutPolicy.State state) {
        cache.beginWrite(userId, state);
        MavLock.d("[firestore.write] GỬI users/" + userId + " failedAuthCount=" + state.getFailedCount()
                + " lockedUntil=" + state.getLockedUntil());
        backend.write(userId, state, () -> {
            cache.endWrite(userId, true);
            MavLock.d("[firestore.write] THÀNH CÔNG failedAuthCount=" + state.getFailedCount());
        }, e -> {
            cache.endWrite(userId, false);
            MavLock.d("[firestore.write] LỖI failedAuthCount=" + state.getFailedCount() + ": " + e
                    + " -> giữ bộ đếm của máy, không để server cũ xóa");
        });
    }

    @Override
    public void lockAccount(@NonNull String userId) {
        backend.lock(userId, () -> MavLock.d("[firestore.lock] THÀNH CÔNG status=LOCKED"),
                e -> MavLock.d("[firestore.lock] LỖI không khóa được tài khoản: " + e));
    }

    private static final class FirestoreBackend implements Backend {
        private final FirebaseFirestore db;

        FirestoreBackend(FirebaseFirestore db) {
            this.db = db;
        }

        @Override
        public void read(@NonNull String userId, @NonNull Consumer<LockoutPolicy.State> onSuccess,
                         @NonNull Consumer<Exception> onFailure) {
            db.collection(FirestoreMappers.USERS).document(userId).get()
                    .addOnSuccessListener(doc -> onSuccess.accept(parse(doc)))
                    .addOnFailureListener(onFailure::accept);
        }

        @Override
        public void write(@NonNull String userId, @NonNull LockoutPolicy.State state, @NonNull Runnable onSuccess,
                          @NonNull Consumer<Exception> onFailure) {
            Map<String, Object> changes = new LinkedHashMap<>();
            changes.put("failedAuthCount", (long) state.getFailedCount());
            Instant until = state.getLockedUntil();
            changes.put("lockedUntil", until == null ? null : FirestoreMappers.timestamp(until));
            db.collection(FirestoreMappers.USERS).document(userId).update(changes)
                    .addOnSuccessListener(v -> onSuccess.run())
                    .addOnFailureListener(onFailure::accept);
        }

        @Override
        public void lock(@NonNull String userId, @NonNull Runnable onSuccess, @NonNull Consumer<Exception> onFailure) {
            db.collection(FirestoreMappers.USERS).document(userId).update("status", "LOCKED")
                    .addOnSuccessListener(v -> onSuccess.run())
                    .addOnFailureListener(onFailure::accept);
        }
    }
}
