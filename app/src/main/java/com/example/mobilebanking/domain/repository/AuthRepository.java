package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.customer.LoginResult;
import com.example.mobilebanking.domain.model.customer.User;

/**
 * Hợp đồng xác thực. Mỗi hàm bất đồng bộ trả LiveData phát LOADING rồi SUCCESS hoặc ERROR.
 * Có bản mock (MockAuthRepository); bản Firebase sẽ cài đặt cùng interface.
 */
public interface AuthRepository {

    /**
     * Thông báo khi sai số điện thoại hoặc mật khẩu. Là hằng chung để lớp trình bày nhận ra đúng loại lỗi này (không phải
     * mất mạng hay bị giới hạn) mà đếm lần đăng nhập sai.
     */
    String MSG_WRONG_CREDENTIALS = "Thông tin đăng nhập hoặc mật khẩu không đúng.";

    /** Kiểm tra số điện thoại/CCCD/tên đăng nhập và mật khẩu. */
    @NonNull
    LiveData<Resource<LoginResult>> login(@NonNull String loginId, @NonNull String password);

    /** Gửi OTP đặt lại mật khẩu. Luôn báo thành công với số hợp lệ để không lộ số nào đã đăng ký. */
    @NonNull
    LiveData<Resource<Boolean>> requestPasswordReset(@NonNull String phone);

    /** Lưu PIN Smart OTP (6 số) cho thiết bị hiện tại và hoàn tất đăng nhập. */
    @NonNull
    LiveData<Resource<Boolean>> setupSmartOtp(@NonNull String userId, @NonNull String pin);

    /** Hoàn tất đăng nhập khi mọi bước đã đạt (ví dụ vừa đổi mật khẩu bắt buộc và không còn bước nào khác). */
    void completeLogin(@NonNull String userId);

    void logout();

    /** Người dùng đã đăng nhập xong hoàn toàn, null nếu chưa. */
    @Nullable
    User getCurrentUser();
}
