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

    public LoginResult(@NonNull User user, boolean requiresDeviceVerification, boolean requiresSmartOtpSetup) {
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

    /** Đăng nhập xong hoàn toàn, có thể vào Home. */
    public boolean isComplete() {
        return !requiresDeviceVerification && !requiresSmartOtpSetup;
    }
}
