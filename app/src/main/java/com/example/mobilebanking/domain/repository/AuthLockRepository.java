package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.LockoutPolicy;

/**
 * Bản sao bộ đếm sai trên server (users/{uid}.failedAuthCount, lockedUntil, status) để khóa có hiệu lực qua thiết bị và để
 * cán bộ mở khóa được. Mọi hàm là "cố gắng hết sức": mất mạng thì trả null hoặc bỏ qua, máy vẫn tự khóa bằng bộ đếm cục bộ.
 * Bộ đếm phía client có thể bị kẻ sửa APK đặt lại (T6 còn tồn dư mức trung bình).
 */
public interface AuthLockRepository {

    /** Trạng thái trên server, null nếu không đọc được. */
    @Nullable
    LockoutPolicy.State read(@NonNull String userId);

    void write(@NonNull String userId, @NonNull LockoutPolicy.State state);

    /** Đặt users/{uid}.status = LOCKED (vượt ngưỡng sai); chỉ cán bộ mở lại được. */
    void lockAccount(@NonNull String userId);

    /** Không đồng bộ gì (chế độ mock, test). */
    AuthLockRepository NONE = new AuthLockRepository() {
        @Nullable
        @Override
        public LockoutPolicy.State read(@NonNull String userId) {
            return null;
        }

        @Override
        public void write(@NonNull String userId, @NonNull LockoutPolicy.State state) {
        }

        @Override
        public void lockAccount(@NonNull String userId) {
        }
    };
}
