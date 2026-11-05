package com.example.mobilebanking.domain.rules;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Quy tắc PIN Smart OTP: đúng 6 chữ số, không toàn số giống nhau (000000, 111111...) và không dãy tăng hoặc giảm liên
 * tiếp (123456, 654321, 345678, 567890, 098765...). Thuần Java.
 */
public final class PinPolicy {

    public static final int LENGTH = 6;

    public enum Error { NOT_SIX_DIGITS, ALL_SAME_DIGITS, SEQUENTIAL }

    private PinPolicy() {
    }

    /** Lý do PIN không hợp lệ, null nếu hợp lệ. */
    @Nullable
    public static Error validate(@Nullable String pin) {
        if (pin == null || pin.length() != LENGTH) {
            return Error.NOT_SIX_DIGITS;
        }
        int[] digits = new int[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            char c = pin.charAt(i);
            if (c < '0' || c > '9') {
                return Error.NOT_SIX_DIGITS;
            }
            digits[i] = c - '0';
        }
        if (isRun(digits, 0)) {
            return Error.ALL_SAME_DIGITS;
        }
        if (isRun(digits, 1) || isRun(digits, 9)) {
            return Error.SEQUENTIAL;
        }
        return null;
    }

    public static boolean isValid(@Nullable String pin) {
        return validate(pin) == null;
    }

    /**
     * PIN trùng ngày sinh của chủ tài khoản (ddMMyy, yyMMdd, MMddyy): dễ đoán nên không cho dùng (Figma: "không dùng
     * ngày sinh"). Kiểm riêng vì {@link #validate} không biết ngày sinh.
     */
    public static boolean matchesBirthDate(@Nullable String pin, @Nullable LocalDate birthDate) {
        if (pin == null || birthDate == null) {
            return false;
        }
        for (String pattern : new String[]{"ddMMyy", "yyMMdd", "MMddyy"}) {
            if (pin.equals(birthDate.format(DateTimeFormatter.ofPattern(pattern)))) {
                return true;
            }
        }
        return false;
    }

    /** Mọi cặp liền kề cách nhau đúng {@code step} (theo modulo 10, nên 9 sang 0 vẫn là tăng 1). */
    private static boolean isRun(@NonNull int[] digits, int step) {
        for (int i = 1; i < digits.length; i++) {
            if ((digits[i] - digits[i - 1] + 10) % 10 != step) {
                return false;
            }
        }
        return true;
    }
}
