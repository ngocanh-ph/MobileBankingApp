package com.example.mobilebanking.domain.repository.identity;

import com.example.mobilebanking.domain.model.identity.OtpCheck;
import androidx.annotation.NonNull;

/**
 * Kiểm tra Smart OTP khi xác nhận giao dịch. Bản thật ({@code SmartOtpVerifier}) mở khóa secret bằng PIN hoặc vân tay,
 * sinh và kiểm mã TOTP (RFC 6238, cửa sổ +-1 bước), đếm sai và khóa tạm. Bản mock chấp nhận một mã cố định (chỉ build debug).
 */
public interface OtpVerifier {

    boolean verify(@NonNull String userId, @NonNull String code);

    /** Như {@link #verify} nhưng cho biết rõ lý do (sai, đang khóa, khóa tài khoản). */
    @NonNull
    default OtpCheck check(@NonNull String userId, @NonNull String code) {
        return verify(userId, code) ? OtpCheck.ok() : OtpCheck.wrong(0);
    }

    /** Khách đã mở khóa bằng vân tay: {@code secret} là secret TOTP do khóa Keystore gắn sinh trắc học giải mã. */
    @NonNull
    default OtpCheck checkUnlockedSecret(@NonNull String userId, @NonNull byte[] secret) {
        return OtpCheck.wrong(0);
    }
}
