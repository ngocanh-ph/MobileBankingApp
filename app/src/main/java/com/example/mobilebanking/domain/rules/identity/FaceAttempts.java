package com.example.mobilebanking.domain.rules.identity;

/**
 * Bộ đếm lần quét mặt không khớp của MỘT giao dịch (reset mỗi lượt xác thực mới, không dùng chung với bộ đếm Smart OTP).
 * Hết {@link #MAX_ATTEMPTS} lần thì giao dịch bị hủy. Thuần Java.
 */
public final class FaceAttempts {

    public static final int MAX_ATTEMPTS = 3;

    private int failures;

    public void reset() {
        failures = 0;
    }

    /** Ghi nhận một lần không khớp; true nếu vừa hết lượt. */
    public boolean recordFailure() {
        if (failures < MAX_ATTEMPTS) {
            failures++;
        }
        return isExhausted();
    }

    public int failures() {
        return failures;
    }

    public int remaining() {
        return MAX_ATTEMPTS - failures;
    }

    public boolean isExhausted() {
        return failures >= MAX_ATTEMPTS;
    }
}
