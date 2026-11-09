package com.example.mobilebanking.domain.model.customer;

import androidx.annotation.NonNull;

/**
 * Kết quả bước kiểm tra mật khẩu. Hai cờ cho biết còn bước nào phải làm trước khi vào Home: đổi mật khẩu tạm
 * (lần đăng nhập đầu) và thiết lập PIN Smart OTP. Không còn bước xác thực vân tay cho thiết bị mới ở lúc đăng nhập
 * (đã bỏ 09/11/2026); thiết bị lạ chỉ phải tạo lại PIN Smart OTP, còn quy tắc sinh trắc học cho giao dịch giữ nguyên.
 */
public final class LoginResult {

    private final User user;
    private final boolean requiresSmartOtpSetup;
    private final boolean requiresPasswordChange;

    public LoginResult(@NonNull User user, boolean requiresSmartOtpSetup) {
        this(user, requiresSmartOtpSetup, false);
    }

    /** {@code requiresPasswordChange}: khách dùng mật khẩu tạm, phải đổi mật khẩu trước mọi bước khác. */
    public LoginResult(@NonNull User user, boolean requiresSmartOtpSetup, boolean requiresPasswordChange) {
        this.requiresPasswordChange = requiresPasswordChange;
        this.user = user;
        this.requiresSmartOtpSetup = requiresSmartOtpSetup;
    }

    @NonNull
    public User getUser() {
        return user;
    }

    public boolean requiresSmartOtpSetup() {
        return requiresSmartOtpSetup;
    }

    public boolean requiresPasswordChange() {
        return requiresPasswordChange;
    }

    /**
     * Bản sao đã đổi mật khẩu xong. Đổi mật khẩu bắt buộc chỉ xảy ra ở lần đăng nhập ĐẦU của khách; còn lại là tạo
     * PIN Smart OTP.
     */
    @NonNull
    public LoginResult afterPasswordChanged() {
        return new LoginResult(user, requiresSmartOtpSetup, false);
    }

    /** Đăng nhập xong hoàn toàn, có thể vào Home. */
    public boolean isComplete() {
        return !requiresSmartOtpSetup && !requiresPasswordChange;
    }
}
