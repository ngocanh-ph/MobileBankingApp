package com.example.mobilebanking.domain.rules.banking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Quy tắc số tài khoản (Product Definition): tài khoản nội bộ MAV đúng 10 chữ số, duy nhất;
 * tài khoản ngân hàng khác (liên ngân hàng mô phỏng) từ 8 đến 16 chữ số. Thuần Java, test bằng JUnit.
 */
public final class AccountNumberRule {

    public static final int INTERNAL_LENGTH = 10;
    public static final int EXTERNAL_MIN_LENGTH = 8;
    public static final int EXTERNAL_MAX_LENGTH = 16;

    private static final Pattern INTERNAL = Pattern.compile("\\d{" + INTERNAL_LENGTH + "}");
    private static final Pattern EXTERNAL =
            Pattern.compile("\\d{" + EXTERNAL_MIN_LENGTH + "," + EXTERNAL_MAX_LENGTH + "}");

    private AccountNumberRule() {
    }

    public static boolean isValidInternal(@Nullable String number) {
        return number != null && INTERNAL.matcher(number).matches();
    }

    public static boolean isValidExternal(@Nullable String number) {
        return number != null && EXTERNAL.matcher(number).matches();
    }

    /** Chia nhóm 4 chữ số để hiển thị, nhóm cuối có thể ngắn hơn: "3344345334" thành "3344 3453 34". */
    @NonNull
    public static String format(@NonNull String number) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < number.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                out.append(' ');
            }
            out.append(number.charAt(i));
        }
        return out.toString();
    }
}
