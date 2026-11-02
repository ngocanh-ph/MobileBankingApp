package com.example.mobilebanking.data.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.usecase.identity.SmartOtpManager;

import com.example.mobilebanking.domain.repository.identity.OtpVerifier;

/**
 * Mock Smart OTP: chấp nhận đúng một mã cố định, khai báo MỘT chỗ duy nhất ở {@link #ACCEPTED_CODE}
 * (cũng là OTP thiết bị mới của MockAuthRepository). Sẽ thay bằng TOTP thật (RFC 6238, khóa trong Android Keystore,
 * mở bằng PIN hoặc vân tay, cửa sổ ±1 bước) ở khối bảo mật; xem docs/BACKLOG.md.
 */
public class MockOtpVerifier implements OtpVerifier {

    /** Mã Smart OTP/PIN dùng để thử trên bản mock. */
    public static final String ACCEPTED_CODE = "123456";

    private final SmartOtpManager manager;

    /** Không có manager (test): chỉ nhận mã cố định. */
    public MockOtpVerifier() {
        this(null);
    }

    /**
     * Có manager: khách đã tạo PIN Smart OTP thì mã nhập khi xác nhận giao dịch phải đúng PIN đó (đổi PIN có hiệu lực
     * ngay); chưa có PIN thì dùng mã cố định để thử.
     */
    public MockOtpVerifier(@Nullable SmartOtpManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean verify(@NonNull String userId, @NonNull String code) {
        if (manager != null && manager.isActive(userId)) {
            return manager.verifyPin(userId, code);
        }
        return ACCEPTED_CODE.equals(code);
    }
}
