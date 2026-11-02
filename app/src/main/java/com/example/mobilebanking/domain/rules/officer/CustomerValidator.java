package com.example.mobilebanking.domain.rules.officer;

import com.example.mobilebanking.domain.rules.identity.AuthValidator;
import com.example.mobilebanking.domain.rules.identity.ValidationError;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/**
 * Kiểm tra dữ liệu khách hàng cán bộ nhập ở quầy (Product Definition mục 2): CCCD 12 số, số điện thoại 10 số bắt
 * đầu bằng 0, ngày sinh dd/MM/yyyy đủ 18 tuổi, email (không bắt buộc). Thuần Java; mỗi hàm trả null khi hợp lệ.
 */
public final class CustomerValidator {

    public static final int MIN_AGE_YEARS = 18;
    public static final int MAX_AGE_YEARS = 120;
    public static final int MAX_ADDRESS_LENGTH = 200;
    public static final int MAX_NAME_LENGTH = 80;

    private static final Pattern CITIZEN_ID = Pattern.compile("\\d{12}");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private CustomerValidator() {
    }

    /** Bỏ khoảng trắng thừa đầu/cuối và giữa các từ: "  Phạm   Ngọc Anh " thành "Phạm Ngọc Anh". */
    @NonNull
    public static String normalizeName(@Nullable String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
    }

    /** Bỏ mọi khoảng trắng: "079 305 001234" thành "079305001234". */
    @NonNull
    public static String normalizeDigits(@Nullable String raw) {
        return raw == null ? "" : raw.replaceAll("\\s+", "");
    }

    /** Họ tên: có ít nhất hai từ, không chứa chữ số, tối đa {@value #MAX_NAME_LENGTH} ký tự. */
    @Nullable
    public static ValidationError validateFullName(@Nullable String raw) {
        String name = normalizeName(raw);
        if (name.isEmpty()) {
            return ValidationError.EMPTY;
        }
        if (name.length() > MAX_NAME_LENGTH || name.matches(".*\\d.*") || !name.contains(" ")) {
            return ValidationError.INVALID_FORMAT;
        }
        return null;
    }

    @Nullable
    public static ValidationError validateNationalId(@Nullable String raw) {
        String id = normalizeDigits(raw);
        if (id.isEmpty()) {
            return ValidationError.EMPTY;
        }
        return CITIZEN_ID.matcher(id).matches() ? null : ValidationError.INVALID_FORMAT;
    }

    @Nullable
    public static ValidationError validatePhone(@Nullable String raw) {
        return AuthValidator.validatePhone(raw);
    }

    /** Ngày sinh dd/MM/yyyy: đúng định dạng và lịch, không ở tương lai, tuổi từ 18 đến 120. */
    @Nullable
    public static ValidationError validateDateOfBirth(@Nullable String raw, @NonNull LocalDate today) {
        String text = normalizeDigits(raw);
        if (text.isEmpty()) {
            return ValidationError.EMPTY;
        }
        LocalDate date = parseDate(text);
        if (date == null) {
            return ValidationError.INVALID_FORMAT;
        }
        int age = Period.between(date, today).getYears();
        if (date.isAfter(today) || age < MIN_AGE_YEARS || age > MAX_AGE_YEARS) {
            return ValidationError.OUT_OF_RANGE;
        }
        return null;
    }

    /** Email không bắt buộc: để trống là hợp lệ. */
    @Nullable
    public static ValidationError validateEmail(@Nullable String raw) {
        String email = normalizeDigits(raw);
        if (email.isEmpty()) {
            return null;
        }
        return EMAIL.matcher(email).matches() ? null : ValidationError.INVALID_FORMAT;
    }

    /** Địa chỉ không bắt buộc, tối đa {@value #MAX_ADDRESS_LENGTH} ký tự. */
    @Nullable
    public static ValidationError validateAddress(@Nullable String raw) {
        return normalizeName(raw).length() > MAX_ADDRESS_LENGTH ? ValidationError.INVALID_FORMAT : null;
    }

    /** Đọc ngày dd/MM/yyyy chặt chẽ (31/02 là sai); trả null nếu không đúng. */
    @Nullable
    public static LocalDate parseDate(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return LocalDate.parse(normalizeDigits(raw), DATE);
        } catch (DateTimeException e) {
            return null;
        }
    }
}
