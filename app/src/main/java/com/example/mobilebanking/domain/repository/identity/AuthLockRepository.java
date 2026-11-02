package com.example.mobilebanking.domain.repository.identity;

import com.example.mobilebanking.domain.rules.identity.LockoutPolicy;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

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

    /**
     * Ghi và báo kết quả khi xong ({@code true}: server đã nhận đúng {@code state}; {@code false}: lỗi, người gọi giữ cờ
     * "chưa đồng bộ" để thử lại). Bản mặc định coi như xong ngay (mock, test).
     */
    default void write(@NonNull String userId, @NonNull LockoutPolicy.State state,
                       @NonNull java.util.function.Consumer<Boolean> done) {
        write(userId, state);
        done.accept(true);
    }

    /**
     * Thời điểm cán bộ mở khóa gần nhất (users.unlockedAt), null nếu chưa từng hoặc chưa đọc được. Đây là dấu DUY NHẤT cho
     * phép app xóa bộ đếm cục bộ theo server.
     */
    @Nullable
    default java.time.Instant readUnlockedAt(@NonNull String userId) {
        return null;
    }

    /**
     * users.status đang là LOCKED trên server (cán bộ khóa, hoặc tự khóa vì sai quá ngưỡng), theo lần đọc gần nhất.
     * Chặn Smart OTP nên khách bị khóa không xác thực được giao dịch nào dù vẫn đang đăng nhập.
     */
    default boolean readAccountLocked(@NonNull String userId) {
        return false;
    }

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
