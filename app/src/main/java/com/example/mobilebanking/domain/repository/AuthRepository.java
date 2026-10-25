package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.User;

/**
 * Hợp đồng xác thực. Mỗi hàm bất đồng bộ trả LiveData phát LOADING rồi SUCCESS hoặc ERROR.
 * Có bản mock (MockAuthRepository); bản Firebase sẽ cài đặt cùng interface.
 */
public interface AuthRepository {

    /** Kiểm tra số điện thoại/CCCD/tên đăng nhập và mật khẩu. */
    @NonNull
    LiveData<Resource<LoginResult>> login(@NonNull String loginId, @NonNull String password);

    /** Gửi OTP đặt lại mật khẩu. Luôn báo thành công với số hợp lệ để không lộ số nào đã đăng ký. */
    @NonNull
    LiveData<Resource<Boolean>> requestPasswordReset(@NonNull String phone);

    /** Gửi lại OTP xác thực thiết bị mới. */
    @NonNull
    LiveData<Resource<Boolean>> requestDeviceOtp(@NonNull String userId);

    /** Xác thực OTP thiết bị mới; thành công thì thiết bị được tin cậy. */
    @NonNull
    LiveData<Resource<LoginResult>> verifyDeviceOtp(@NonNull String userId, @NonNull String otp);

    /**
     * Xác thực thiết bị mới bằng sinh trắc học (vân tay; hệ điều hành đã xác minh ở màn hình trước khi gọi). Thiết bị này
     * chưa nằm trong users/{uid}/devices nên SAU bước này khách vẫn phải tạo PIN Smart OTP mới ({@link #setupSmartOtp}),
     * lúc đó thiết bị mới được đánh dấu tin cậy và khách nhận cảnh báo SECURITY_ALERT.
     */
    @NonNull
    LiveData<Resource<LoginResult>> verifyDeviceBiometric(@NonNull String userId);

    /** Còn token đăng nhập lưu trên máy (khách đã bật đăng nhập sinh trắc) dù app vừa được mở lại. */
    default boolean hasResumableSession() {
        return false;
    }

    /** Hủy token đăng nhập lưu trên máy (không qua được cổng sinh trắc): lần sau phải nhập mật khẩu. */
    default void signOutLocal() {
    }

    /** Lưu PIN Smart OTP (6 số) cho thiết bị hiện tại và hoàn tất đăng nhập. */
    @NonNull
    LiveData<Resource<Boolean>> setupSmartOtp(@NonNull String userId, @NonNull String pin);

    /**
     * Đăng nhập bằng sinh trắc học (khách đã bật, đăng nhập mật khẩu trước đó trên thiết bị này): chỉ vào thẳng khi thiết
     * bị còn tin cậy, đã có Smart OTP và không bị buộc đổi mật khẩu; ngược lại báo lỗi để dùng mật khẩu. Việc xác minh
     * vân tay/khuôn mặt do hệ điều hành làm ở màn hình trước khi gọi.
     */
    @NonNull
    LiveData<Resource<LoginResult>> loginWithBiometric(@NonNull String loginId);

    /** Hoàn tất đăng nhập khi mọi bước đã đạt (ví dụ vừa đổi mật khẩu bắt buộc và không còn bước nào khác). */
    void completeLogin(@NonNull String userId);

    void logout();

    /** Người dùng đã đăng nhập xong hoàn toàn, null nếu chưa. */
    @Nullable
    User getCurrentUser();
}
