package com.example.mobilebanking.data.identity;

import com.example.mobilebanking.data.simulation.DebugFixedOtp;
import androidx.annotation.NonNull;

import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.domain.model.identity.OtpCheck;
import com.example.mobilebanking.domain.repository.identity.OtpVerifier;
import com.example.mobilebanking.domain.usecase.identity.SmartOtpManager;

import java.util.function.BooleanSupplier;

/**
 * Smart OTP thật: PIN (hoặc secret đã mở khóa bằng vân tay) qua {@link SmartOtpManager}. Mã cố định 123456 của bản mock
 * chỉ được nhận khi build debug VÀ công tắc "Cho phép mã Smart OTP cố định" ở màn Cá nhân đang bật (mặc định tắt).
 */
public final class SmartOtpVerifier implements OtpVerifier {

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
        if (fixedCodeAllowed.getAsBoolean() && DebugFixedOtp.ACCEPTED_CODE.equals(code)) {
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
