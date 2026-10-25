package com.example.mobilebanking.data.firebase;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.repository.AuthLockRepository;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bản sao bộ đếm sai ở users/{uid}.failedAuthCount và lockedUntil, và khóa tài khoản (status LOCKED). Được gọi từ luồng
 * chính (màn nhập PIN) nên KHÔNG chờ mạng: {@link #read} trả giá trị đã nạp gần nhất (và làm mới ngầm cho lần sau), ghi và
 * khóa là ghi nền (Firestore xếp hàng khi mất mạng, thứ tự được giữ nên mỗi lần sai tăng đúng 1 như Rules v3 yêu cầu).
 */
public final class FirestoreAuthLockRepository implements AuthLockRepository {

    private static final String TAG = "FirestoreAuthLock";

    private final FirebaseFirestore db;
    private final Map<String, LockoutPolicy.State> cache = new ConcurrentHashMap<>();

    public FirestoreAuthLockRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    @Nullable
    @Override
    public LockoutPolicy.State read(@NonNull String userId) {
        refresh(userId);
        return cache.get(userId);
    }

    /** Nạp ngầm trạng thái từ server (cán bộ mở khóa sẽ có hiệu lực ở lần kiểm tra kế tiếp). */
    public void refresh(@NonNull String userId) {
        db.collection(FirestoreMappers.USERS).document(userId).get()
                .addOnSuccessListener(doc -> cache.put(userId, parse(doc)))
                .addOnFailureListener(e -> Log.w(TAG, "Không đọc được bộ đếm sai", e));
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
        cache.put(userId, state);
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("failedAuthCount", (long) state.getFailedCount());
        Instant until = state.getLockedUntil();
        changes.put("lockedUntil", until == null ? null : FirestoreMappers.timestamp(until));
        db.collection(FirestoreMappers.USERS).document(userId).update(changes)
                .addOnFailureListener(e -> Log.w(TAG, "Không ghi được bộ đếm sai", e));
    }

    @Override
    public void lockAccount(@NonNull String userId) {
        db.collection(FirestoreMappers.USERS).document(userId).update("status", "LOCKED")
                .addOnFailureListener(e -> Log.w(TAG, "Không khóa được tài khoản", e));
    }
}
