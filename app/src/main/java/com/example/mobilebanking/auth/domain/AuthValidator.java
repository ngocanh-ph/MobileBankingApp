package com.example.mobilebanking.auth.domain;

import com.example.mobilebanking.common.domain.ValidationError;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Quy tắc kiểm tra dữ liệu đăng nhập, OTP và PIN. Thuần Java, không phụ thuộc Android
 * để test được bằng JUnit. Mỗi hàm trả null khi hợp lệ.
 */
public final class AuthValidator {

    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int OTP_LENGTH = 6;
    public static final int PIN_LENGTH = 6;

    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final Pattern PHONE = Pattern.compile("0\\d{9}");
    private static final Pattern CITIZEN_ID = Pattern.compile("\\d{12}");
    private static final Pattern OFFICER_USERNAME = Pattern.compile("[A-Za-z][A-Za-z0-9._]{3,19}");
    private static final Pattern CODE = Pattern.compile("\\d{" + OTP_LENGTH + "}");

    private AuthValidator() {
    }

    /** Bỏ khoảng trắng đầu/cuối và giữa (người dùng hay gõ "0901 234 567"). */
    @NonNull
    public static String normalizeLoginId(@Nullable String raw) {
        return raw == null ? "" : raw.replaceAll("\\s+", "");
    }

    /** Số điện thoại 10 số bắt đầu bằng 0, CCCD 12 số, hoặc tên đăng nhập cán bộ. */
    @Nullable
    public static ValidationError validateLoginId(@Nullable String raw) {
        String id = normalizeLoginId(raw);
        if (id.isEmpty()) {
            return ValidationError.EMPTY;
        }
        if (DIGITS.matcher(id).matches()) {
            return PHONE.matcher(id).matches() || CITIZEN_ID.matcher(id).matches()
                    ? null : ValidationError.INVALID_FORMAT;
        }
        return OFFICER_USERNAME.matcher(id).matches() ? null : ValidationError.INVALID_FORMAT;
    }

    @Nullable
    public static ValidationError validatePassword(@Nullable String password) {
        if (password == null || password.isEmpty()) {
            return ValidationError.EMPTY;
        }
        return password.length() < MIN_PASSWORD_LENGTH ? ValidationError.TOO_SHORT : null;
    }

    /** Số điện thoại đăng ký dùng cho "Quên mật khẩu". */
    @Nullable
    public static ValidationError validatePhone(@Nullable String raw) {
        String phone = normalizeLoginId(raw);
        if (phone.isEmpty()) {
            return ValidationError.EMPTY;
        }
        return PHONE.matcher(phone).matches() ? null : ValidationError.INVALID_FORMAT;
    }

    /** Mã OTP gồm đúng 6 chữ số. */
    @Nullable
    public static ValidationError validateOtp(@Nullable String code) {
        return code != null && CODE.matcher(code).matches() ? null : ValidationError.INCOMPLETE;
    }

    /** PIN Smart OTP gồm đúng 6 chữ số. */
    @Nullable
    public static ValidationError validatePin(@Nullable String pin) {
        return validateOtp(pin);
    }
}
