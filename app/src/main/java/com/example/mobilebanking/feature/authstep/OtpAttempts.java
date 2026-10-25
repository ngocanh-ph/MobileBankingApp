package com.example.mobilebanking.feature.authstep;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.security.OtpCheck;
import com.example.mobilebanking.domain.security.OtpVerifier;

import java.time.Duration;

/**
 * Bộ đếm lần nhập Smart OTP của MỘT lượt xác thực giao dịch, dùng chung cho cả bốn luồng (chuyển tiền, tiện ích, sản phẩm,
 * hạn mức). Sai quá {@value #MAX} lần trong lượt thì hủy giao dịch (TOO_MANY). Khóa tạm và khóa tài khoản theo thời gian
 * (T6) do {@link OtpVerifier} quyết định và bền qua các lượt; khi bị chặn thì lượt này không bị tính thêm lần sai.
 */
public final class OtpAttempts {

    public static final int MAX = 3;

    private int failures;
    private Duration lockedFor = Duration.ZERO;
    private boolean accountLocked;
    private boolean notActive;

    public void reset() {
        failures = 0;
        lockedFor = Duration.ZERO;
        accountLocked = false;
        notActive = false;
    }

    public int remaining() {
        return Math.max(0, MAX - failures);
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
                failures = 0;
                return AuthStepHost.OtpOutcome.ACCEPTED;
            case WRONG:
                failures++;
                return failures >= MAX ? AuthStepHost.OtpOutcome.TOO_MANY : AuthStepHost.OtpOutcome.WRONG;
            case LOCKED:
                lockedFor = check.getLockedFor();
                return AuthStepHost.OtpOutcome.LOCKED;
            case ACCOUNT_LOCKED:
                accountLocked = true;
                return AuthStepHost.OtpOutcome.LOCKED;
            default:
                notActive = true;
                return AuthStepHost.OtpOutcome.LOCKED;
        }
    }
}
