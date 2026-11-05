package com.example.mobilebanking.domain.rules;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * Chính sách mật khẩu mới (Figma: Đổi mật khẩu): từ 8 đến 20 ký tự, có chữ hoa, chữ thường, chữ số, ký tự đặc biệt
 * và phải khác mật khẩu hiện tại. Thuần Java; {@link #unmet} cho biết còn thiếu điều kiện nào để màn hình tick từng dòng.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    /** Figma V3: mật khẩu từ 8 đến 20 ký tự. */
    public static final int MAX_LENGTH = 20;

    /** Các điều kiện của một mật khẩu hợp lệ. */
    public enum Rule { MIN_LENGTH, UPPER_AND_LOWER, DIGIT, SPECIAL, DIFFERENT_FROM_OLD }

    private PasswordPolicy() {
    }

    /** Các điều kiện CHƯA đạt; rỗng nghĩa là hợp lệ. {@code oldPassword} null thì bỏ qua điều kiện "khác mật khẩu cũ". */
    @NonNull
    public static Set<Rule> unmet(@Nullable String password, @Nullable String oldPassword) {
        String p = password == null ? "" : password;
        Set<Rule> missing = EnumSet.noneOf(Rule.class);
        if (p.length() < MIN_LENGTH || p.length() > MAX_LENGTH) {
            missing.add(Rule.MIN_LENGTH);
        }
        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean special = false;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (Character.isUpperCase(c)) {
                upper = true;
            } else if (Character.isLowerCase(c)) {
                lower = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            } else if (!Character.isWhitespace(c) && !Character.isLetter(c)) {
                special = true;
            }
        }
        if (!(upper && lower)) {
            missing.add(Rule.UPPER_AND_LOWER);
        }
        if (!digit) {
            missing.add(Rule.DIGIT);
        }
        if (!special) {
            missing.add(Rule.SPECIAL);
        }
        if (oldPassword != null && p.equals(oldPassword)) {
            missing.add(Rule.DIFFERENT_FROM_OLD);
        }
        return missing;
    }

    public static boolean isValid(@Nullable String password, @Nullable String oldPassword) {
        return unmet(password, oldPassword).isEmpty();
    }

    /** Độ mạnh 0 đến 4: số nhóm đã đạt trong (đủ dài, chữ hoa và thường, chữ số, ký tự đặc biệt). */
    public static int strength(@Nullable String password) {
        Set<Rule> missing = unmet(password, null);
        int score = 4;
        if (missing.contains(Rule.MIN_LENGTH)) {
            score--;
        }
        if (missing.contains(Rule.UPPER_AND_LOWER)) {
            score--;
        }
        if (missing.contains(Rule.DIGIT)) {
            score--;
        }
        if (missing.contains(Rule.SPECIAL)) {
            score--;
        }
        return password == null || password.isEmpty() ? 0 : score;
    }
}
