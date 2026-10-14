package com.example.mobilebanking.core;

import androidx.annotation.NonNull;

/**
 * Tiền luôn là long (đơn vị đồng), không bao giờ float/double. Lớp này chỉ định dạng hiển thị
 * kiểu Việt Nam: dấu chấm phân cách hàng nghìn và ký hiệu ₫ ("1.234.567 ₫").
 */
public final class Money {

    public static final String CURRENCY_SYMBOL = "₫";
    /** Dấu trừ thật (U+2212) như thiết kế Figma, không dùng gạch nối. */
    public static final char MINUS = '−';

    private Money() {
    }

    /** "1.234.567 ₫"; số âm có dấu trừ phía trước: "−35.430 ₫". */
    @NonNull
    public static String format(long vnd) {
        String digits = Long.toString(vnd);
        boolean negative = digits.startsWith("-");
        if (negative) {
            digits = digits.substring(1);
        }
        return (negative ? String.valueOf(MINUS) : "") + group(digits) + " " + CURRENCY_SYMBOL;
    }

    /** Số tiền dương chỉ có dấu chấm phân cách, không ký hiệu: "12.000.000" (dùng khi người dùng đang gõ). */
    @NonNull
    public static String formatPlain(long vnd) {
        String digits = Long.toString(vnd);
        boolean negative = digits.startsWith("-");
        if (negative) {
            digits = digits.substring(1);
        }
        return (negative ? String.valueOf(MINUS) : "") + group(digits);
    }

    /** Số tiền dương kèm dấu theo chiều: "+5.500.000 ₫" (vào) hoặc "−2.000.000 ₫" (ra). */
    @NonNull
    public static String formatSigned(long amount, boolean incoming) {
        String digits = Long.toString(amount);
        if (digits.startsWith("-")) {
            digits = digits.substring(1);
        }
        return (incoming ? "+" : String.valueOf(MINUS)) + group(digits) + " " + CURRENCY_SYMBOL;
    }

    /** Cộng an toàn, ném ArithmeticException nếu tràn thay vì sai âm thầm. */
    public static long sum(long... amounts) {
        long total = 0;
        for (long amount : amounts) {
            total = Math.addExact(total, amount);
        }
        return total;
    }

    private static String group(String digits) {
        StringBuilder out = new StringBuilder();
        int len = digits.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 3 == 0) {
                out.append('.');
            }
            out.append(digits.charAt(i));
        }
        return out.toString();
    }
}
