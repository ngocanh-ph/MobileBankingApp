package com.example.mobilebanking.presentation.identity.auth;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.identity.OtpCheck;
import com.example.mobilebanking.domain.repository.identity.OtpVerifier;

import java.time.Duration;

/**
 * Kết quả nhập Smart OTP của MỘT lượt xác thực giao dịch, dùng chung cho cả bốn luồng (chuyển tiền, tiện ích, sản phẩm,
 * hạn mức). Chỉ có MỘT ngưỡng: bộ đếm sai cộng dồn và bền do {@link OtpVerifier} (LockoutPolicy theo policy.otpMaxAttempts)
 * quyết định, lượt này không tự đếm riêng. Mỗi lần sai báo "còn N lần"; lần sai chạm ngưỡng (khóa vừa kích hoạt) thì trả
 * TOO_MANY để luồng hủy giao dịch. Đang bị khóa từ trước thì trả LOCKED (không tính là một lần sai).
 */
public final class OtpAttempts {

    private int remaining;
    private Duration lockedFor = Duration.ZERO;
    private boolean accountLocked;
    private boolean notActive;

    public void reset() {
        remaining = 0;
        lockedFor = Duration.ZERO;
        accountLocked = false;
        notActive = false;
    }

    /** Số lần nhập sai nữa thì bị khóa, theo lần kiểm gần nhất (chỉ có nghĩa sau một kết quả WRONG). */
    public int remaining() {
        return remaining;
    }

    /** Thời gian khóa tạm còn lại ở lần kiểm gần nhất (0 nếu không bị khóa). */
    @NonNull
    public Duration lockedFor() {
        return lockedFor;
    }

    public boolean isAccountLocked() {
        return accountLocked;
    }

    /** Smart OTP chưa kích hoạt trên thiết bị này hoặc khóa đã mất: phải thiết lập lại. */
    public boolean isNotActive() {
        return notActive;
    }

    @NonNull
    public AuthStepHost.OtpOutcome enter(@NonNull OtpVerifier verifier, @NonNull String userId, @NonNull String code) {
        return map(verifier.check(userId, code));
    }

    /** Khách đã mở khóa bằng vân tay: {@code secret} do khóa Keystore sinh trắc giải mã; mảng được xóa sau khi kiểm. */
    @NonNull
    public AuthStepHost.OtpOutcome enterSecret(@NonNull OtpVerifier verifier, @NonNull String userId,
                                               @NonNull byte[] secret) {
        try {
            return map(verifier.checkUnlockedSecret(userId, secret));
        } finally {
            java.util.Arrays.fill(secret, (byte) 0);
        }
    }

    @NonNull
    private AuthStepHost.OtpOutcome map(@NonNull OtpCheck check) {
        lockedFor = Duration.ZERO;
        accountLocked = false;
        notActive = false;
        switch (check.getStatus()) {
            case OK:
                remaining = 0;
                return AuthStepHost.OtpOutcome.ACCEPTED;
            case WRONG:
                remaining = check.getAttemptsLeft();
                return AuthStepHost.OtpOutcome.WRONG;
            case LOCKED:
                lockedFor = check.getLockedFor();
                return check.isTriggered() ? AuthStepHost.OtpOutcome.TOO_MANY : AuthStepHost.OtpOutcome.LOCKED;
            case ACCOUNT_LOCKED:
                accountLocked = true;
                return check.isTriggered() ? AuthStepHost.OtpOutcome.TOO_MANY : AuthStepHost.OtpOutcome.LOCKED;
            default:
                notActive = true;
                return AuthStepHost.OtpOutcome.LOCKED;
        }
    }
}
