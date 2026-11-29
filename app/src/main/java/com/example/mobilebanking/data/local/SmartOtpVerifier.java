package com.example.mobilebanking.data.local;

import androidx.annotation.NonNull;

import com.example.mobilebanking.common.MavLock;
import com.example.mobilebanking.domain.port.OtpCheck;
import com.example.mobilebanking.domain.port.OtpVerifier;
import com.example.mobilebanking.domain.usecase.security.SmartOtpManager;

import java.util.function.BooleanSupplier;

/**
 * Smart OTP thật: PIN (hoặc secret đã mở khóa bằng vân tay) qua {@link SmartOtpManager}. Mã cố định 123456
 * chỉ được nhận khi build debug VÀ công tắc "Cho phép mã Smart OTP cố định" ở màn Cá nhân đang bật (mặc định tắt).
 */
public final class SmartOtpVerifier implements OtpVerifier {

    /** Mã cố định chỉ nhận ở bản debug khi bật công tắc "Cho phép mã Smart OTP cố định" (mặc định tắt). */
    public static final String FIXED_DEBUG_CODE = "123456";

    private final SmartOtpManager manager;
    private final BooleanSupplier fixedCodeAllowed;

    public SmartOtpVerifier(@NonNull SmartOtpManager manager, @NonNull BooleanSupplier fixedCodeAllowed) {
        this.manager = manager;
        this.fixedCodeAllowed = fixedCodeAllowed;
    }

    @Override
    public boolean verify(@NonNull String userId, @NonNull String code) {
        return check(userId, code).isOk();
    }

    @NonNull
    @Override
    public OtpCheck check(@NonNull String userId, @NonNull String code) {
        if (fixedCodeAllowed.getAsBoolean() && SmartOtpVerifier.FIXED_DEBUG_CODE.equals(code)) {
            // Mã cố định chỉ thay PIN đúng, không được vượt khóa: đang khóa tạm/khóa tài khoản thì vẫn bị chặn
            OtpCheck lock = manager.lockStatus(userId);
            MavLock.d("[verify] màn=" + MavLock.currentScreen() + " hàm=SmartOtpVerifier.check mã cố định 123456 -> "
                    + (lock.isOk() ? "ĐÚNG (không đếm, không ghi)" : "BỊ CHẶN " + lock.getStatus() + " vì đang khóa"));
            return lock;
        }
        return manager.authorizeWithPin(userId, code);
    }

    @NonNull
    @Override
    public OtpCheck checkUnlockedSecret(@NonNull String userId, @NonNull byte[] secret) {
        return manager.authorizeWithSecret(userId, secret);
    }
}
