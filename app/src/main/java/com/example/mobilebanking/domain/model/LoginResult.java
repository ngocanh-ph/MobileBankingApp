package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;

/**
 * Kết quả bước kiểm tra mật khẩu. Hai cờ cho biết còn bước nào phải làm trước khi vào Home:
 * xác thực thiết bị mới (OTP) và thiết lập PIN Smart OTP.
 */
public final class LoginResult {

    private final User user;
    private final boolean requiresDeviceVerification;
    private final boolean requiresSmartOtpSetup;
    private final boolean requiresPasswordChange;

    public LoginResult(@NonNull User user, boolean requiresDeviceVerification, boolean requiresSmartOtpSetup) {
        this(user, requiresDeviceVerification, requiresSmartOtpSetup, false);
    }

    /** {@code requiresPasswordChange}: khách dùng mật khẩu tạm, phải đổi mật khẩu trước mọi bước khác. */
    public LoginResult(@NonNull User user, boolean requiresDeviceVerification, boolean requiresSmartOtpSetup,
                       boolean requiresPasswordChange) {
        this.requiresPasswordChange = requiresPasswordChange;
        this.user = user;
        this.requiresDeviceVerification = requiresDeviceVerification;
        this.requiresSmartOtpSetup = requiresSmartOtpSetup;
    }

    @NonNull
    public User getUser() {
        return user;
    }

    public boolean requiresDeviceVerification() {
        return requiresDeviceVerification;
    }

    public boolean requiresSmartOtpSetup() {
        return requiresSmartOtpSetup;
    }

    public boolean requiresPasswordChange() {
        return requiresPasswordChange;
    }

    /**
     * Bản sao đã đổi mật khẩu xong. Đổi mật khẩu bắt buộc chỉ xảy ra ở lần đăng nhập ĐẦU của khách (thiết bị đầu tiên),
     * mật khẩu tạm vừa nhập đã xác thực thiết bị này nên không cần xác thực thiết bị mới; còn lại là tạo PIN Smart OTP.
     */
    @NonNull
    public LoginResult afterPasswordChanged() {
        return new LoginResult(user, false, requiresSmartOtpSetup, false);
    }

    /** Đăng nhập xong hoàn toàn, có thể vào Home. */
    public boolean isComplete() {
        return !requiresDeviceVerification && !requiresSmartOtpSetup && !requiresPasswordChange;
    }
}
