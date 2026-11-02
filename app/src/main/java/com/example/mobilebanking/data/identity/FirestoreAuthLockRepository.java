package com.example.mobilebanking.data.identity;

import com.example.mobilebanking.data.firebase.FirestoreMappers;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.domain.repository.identity.AuthLockRepository;
import com.example.mobilebanking.domain.rules.identity.LockoutPolicy;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Bản sao bộ đếm sai ở users/{uid}.failedAuthCount và lockedUntil, và khóa tài khoản (status LOCKED). Được gọi từ luồng
 * chính (màn nhập PIN) nên KHÔNG chờ mạng: {@link #read} trả giá trị đã nạp gần nhất (và làm mới ngầm cho lần sau), ghi và
 * khóa là ghi nền.
 *
 * <p>Rules v3 chỉ cho tăng failedAuthCount đúng 1 mỗi lần (hoặc về 0), nên một lần ghi lỗi làm mọi lần ghi số tuyệt đối sau
 * đó bị từ chối. Vì vậy mọi lần ghi đi qua một bộ đồng bộ theo từng user: biết server đang ở đâu (đọc nếu chưa biết) rồi phát
 * lại từng bước +1 tới đích, mỗi bước chờ bước trước xong. Nhờ đó chỗ chưa đồng bộ (cờ dirty bền vững ở SecretStore) được vá
 * lại khi có mạng. Server chỉ là bản sao; máy mới là nguồn quyết định khóa.
 */
public final class FirestoreAuthLockRepository implements AuthLockRepository {

    /** Nội dung users/{uid} liên quan tới khóa. */
    public static final class ServerDoc {
        public final LockoutPolicy.State state;
        @Nullable
        public final Instant unlockedAt;
        public final boolean accountLocked;

        public ServerDoc(@NonNull LockoutPolicy.State state, @Nullable Instant unlockedAt) {
            this(state, unlockedAt, false);
        }

        public ServerDoc(@NonNull LockoutPolicy.State state, @Nullable Instant unlockedAt, boolean accountLocked) {
            this.state = state;
            this.unlockedAt = unlockedAt;
            this.accountLocked = accountLocked;
        }
    }

    /** Phần chạm Firestore, tách ra để test thay bằng bản giả (callback có thể chạy trễ, lỗi). */
    public interface Backend {
        void read(@NonNull String userId, @NonNull Consumer<ServerDoc> onSuccess,
                  @NonNull Consumer<Exception> onFailure);

        void write(@NonNull String userId, @NonNull LockoutPolicy.State state, @NonNull Runnable onSuccess,
                   @NonNull Consumer<Exception> onFailure);

        void lock(@NonNull String userId, @NonNull Runnable onSuccess, @NonNull Consumer<Exception> onFailure);
    }

    private static final class Sync {
        LockoutPolicy.State target;
        boolean running;
        final List<Consumer<Boolean>> waiters = new ArrayList<>();
    }

    private final Backend backend;
    private final AuthLockCache cache = new AuthLockCache();
    private final Map<String, Sync> syncs = new HashMap<>();
    private final Map<String, Boolean> accountLocked = new java.util.concurrent.ConcurrentHashMap<>();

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

    @Nullable
    @Override
    public Instant readUnlockedAt(@NonNull String userId) {
        return cache.getUnlockedAt(userId);
    }

    @Override
    public boolean readAccountLocked(@NonNull String userId) {
        refresh(userId);
        return Boolean.TRUE.equals(accountLocked.get(userId));
    }

    /** Nạp ngầm trạng thái từ server (cán bộ mở khóa sẽ có hiệu lực ở lần kiểm tra kế tiếp). */
    public void refresh(@NonNull String userId) {
        long ticket = cache.beginRead(userId);
        backend.read(userId, doc -> {
            accountLocked.put(userId, doc.accountLocked);
            boolean applied = cache.applyRead(userId, ticket, doc.state, doc.unlockedAt);
            MavLock.d("[firestore.read] failedAuthCount=" + doc.state.getFailedCount() + " lockedUntil="
                    + doc.state.getLockedUntil() + " unlockedAt=" + doc.unlockedAt
                    + (applied ? " -> NHẬN vào bộ nhớ đệm" : " -> BỎ (cũ hơn lần ghi của máy)"));
        }, e -> MavLock.d("[firestore.read] LỖI không đọc được bộ đếm: " + e));
    }

    @NonNull
    static ServerDoc parse(@NonNull DocumentSnapshot doc) {
        Map<String, Object> data = doc.getData();
        if (data == null) {
            return new ServerDoc(LockoutPolicy.State.none(), null);
        }
        return new ServerDoc(new LockoutPolicy.State((int) FirestoreMappers.num(data, "failedAuthCount", 0),
                FirestoreMappers.instant(data.get("lockedUntil"))), FirestoreMappers.instant(data.get("unlockedAt")),
                "LOCKED".equals(data.get("status")));
    }

    @Override
    public void write(@NonNull String userId, @NonNull LockoutPolicy.State state) {
        write(userId, state, ok -> { });
    }

    @Override
    public void write(@NonNull String userId, @NonNull LockoutPolicy.State state,
                      @NonNull Consumer<Boolean> done) {
        cache.beginWrite(userId, state);
        Sync sync;
        synchronized (syncs) {
            sync = syncs.get(userId);
            if (sync == null) {
                sync = new Sync();
                syncs.put(userId, sync);
            }
        }
        boolean start;
        synchronized (sync) {
            sync.target = state;
            sync.waiters.add(done);
            start = !sync.running;
            sync.running = true;
        }
        MavLock.d("[firestore.write] GỬI users/" + userId + " failedAuthCount=" + state.getFailedCount()
                + " lockedUntil=" + state.getLockedUntil() + (start ? "" : " (gộp vào lượt đồng bộ đang chạy)"));
        if (start) {
            pump(userId, sync);
        }
    }

    /** Bước kế tiếp để đưa server tới {@code target}, hoặc null nếu server đã đủ (hoặc đã cao hơn). */
    @Nullable
    static LockoutPolicy.State nextStep(@NonNull LockoutPolicy.State known, @NonNull LockoutPolicy.State target) {
        boolean sameUntil = millis(known.getLockedUntil()) == millis(target.getLockedUntil());
        if (target.getFailedCount() == 0) {
            return known.getFailedCount() == 0 && known.getLockedUntil() == null ? null : LockoutPolicy.State.none();
        }
        if (known.getFailedCount() < target.getFailedCount()) {
            int step = known.getFailedCount() + 1;
            return new LockoutPolicy.State(step, step == target.getFailedCount() ? target.getLockedUntil() : null);
        }
        if (known.getFailedCount() == target.getFailedCount() && !sameUntil) {
            return target;
        }
        return null;
    }

    private static long millis(@Nullable Instant instant) {
        return instant == null ? -1 : instant.toEpochMilli();
    }

    private void pump(@NonNull String userId, @NonNull Sync sync) {
        LockoutPolicy.State known = cache.confirmed(userId);
        LockoutPolicy.State step = null;
        List<Consumer<Boolean>> finished = null;
        synchronized (sync) {
            if (known != null) {
                step = nextStep(known, sync.target);
                if (step == null) {
                    finished = new ArrayList<>(sync.waiters);
                    sync.waiters.clear();
                    sync.running = false;
                }
            }
        }
        if (finished != null) {
            complete(userId, finished, true);
            return;
        }
        if (known == null) {
            backend.read(userId, doc -> {
                cache.setConfirmed(userId, doc.state);
                cache.applyRead(userId, cache.beginRead(userId), doc.state, doc.unlockedAt);
                MavLock.d("[firestore.sync] đọc server để biết điểm xuất phát: failedAuthCount="
                        + doc.state.getFailedCount());
                pump(userId, sync);
            }, e -> fail(userId, sync, "đọc server trước khi đồng bộ", e));
            return;
        }
        LockoutPolicy.State sending = step;
        backend.write(userId, sending, () -> {
            cache.setConfirmed(userId, sending);
            MavLock.d("[firestore.write] THÀNH CÔNG failedAuthCount=" + sending.getFailedCount());
            pump(userId, sync);
        }, e -> fail(userId, sync, "ghi failedAuthCount=" + sending.getFailedCount(), e));
    }

    private void fail(String userId, Sync sync, String what, Exception e) {
        List<Consumer<Boolean>> finished;
        synchronized (sync) {
            finished = new ArrayList<>(sync.waiters);
            sync.waiters.clear();
            sync.running = false;
        }
        MavLock.d("[firestore.write] LỖI " + what + ": " + e + " -> giữ bộ đếm của máy, đánh dấu chưa đồng bộ");
        complete(userId, finished, false);
    }

    private void complete(String userId, List<Consumer<Boolean>> waiters, boolean ok) {
        for (Consumer<Boolean> waiter : waiters) {
            cache.endWrite(userId);
            waiter.accept(ok);
        }
    }

    @Override
    public void lockAccount(@NonNull String userId) {
        accountLocked.put(userId, true);
        backend.lock(userId, () -> MavLock.d("[firestore.lock] THÀNH CÔNG status=LOCKED"),
                e -> MavLock.d("[firestore.lock] LỖI không khóa được tài khoản: " + e));
    }

    private static final class FirestoreBackend implements Backend {
        private final FirebaseFirestore db;

        FirestoreBackend(FirebaseFirestore db) {
            this.db = db;
        }

        @Override
        public void read(@NonNull String userId, @NonNull Consumer<ServerDoc> onSuccess,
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
