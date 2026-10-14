package com.example.mobilebanking.domain.security;

import androidx.annotation.NonNull;

/**
 * Kiểm tra mã Smart OTP khi xác nhận giao dịch. Bản mock chấp nhận một mã cố định; sẽ thay bằng TOTP thật
 * (RFC 6238, khóa trong Android Keystore, mở bằng PIN hoặc vân tay) ở khối bảo mật.
 */
public interface OtpVerifier {

    boolean verify(@NonNull String userId, @NonNull String code);
}
