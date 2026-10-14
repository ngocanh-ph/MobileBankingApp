package com.example.mobilebanking.data;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.security.OtpVerifier;

/**
 * Mock Smart OTP: chấp nhận đúng một mã cố định, khai báo MỘT chỗ duy nhất ở {@link #ACCEPTED_CODE}
 * (cũng là OTP thiết bị mới của MockAuthRepository). Sẽ thay bằng TOTP thật (RFC 6238, khóa trong Android Keystore,
 * mở bằng PIN hoặc vân tay, cửa sổ ±1 bước) ở khối bảo mật; xem docs/BACKLOG.md.
 */
public class MockOtpVerifier implements OtpVerifier {

    /** Mã Smart OTP/PIN dùng để thử trên bản mock. */
    public static final String ACCEPTED_CODE = "123456";

    @Override
    public boolean verify(@NonNull String userId, @NonNull String code) {
        return ACCEPTED_CODE.equals(code);
    }
}
