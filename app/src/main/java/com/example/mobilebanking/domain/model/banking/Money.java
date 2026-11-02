package com.example.mobilebanking.domain.model.banking;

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

    /**
     * Số tiền rút gọn cho biểu đồ: từ 1 triệu hiện "9,23 tr" (2 chữ số thập phân, bỏ số 0 thừa), từ 1 tỷ hiện "1,2 tỷ",
     * dưới 1 triệu hiện đủ số ("842.000 ₫"). Số âm lấy giá trị tuyệt đối.
     */
    @NonNull
    public static String formatCompact(long vnd) {
        long abs = Math.abs(vnd);
        if (abs >= 1_000_000_000L) {
            return decimal(abs, 1_000_000_000L) + " tỷ";
        }
        if (abs >= 1_000_000L) {
            return decimal(abs, 1_000_000L) + " tr";
        }
        return format(abs);
    }

    /** Số tiền triệu cho bảng lịch trả nợ (Figma): "2,58tr", "497,4tr"; dưới 1 triệu hiện đủ số. */
    @NonNull
    public static String formatMillions(long vnd) {
        long abs = Math.abs(vnd);
        if (abs < 1_000_000L) {
            return formatPlain(abs);
        }
        if (abs >= 100_000_000L) {
            long tenths = (abs * 10 + 500_000L) / 1_000_000L;
            String fraction = tenths % 10 == 0 ? "" : "," + tenths % 10;
            return tenths / 10 + fraction + "tr";
        }
        long hundredths = (abs * 100 + 500_000L) / 1_000_000L;
        return hundredths / 100 + "," + String.format(java.util.Locale.ROOT, "%02d", hundredths % 100) + "tr";
    }

    private static String decimal(long value, long unit) {
        // Làm tròn HALF_UP tới 2 chữ số thập phân bằng số nguyên, rồi bỏ số 0 thừa
        long hundredths = (value * 100 + unit / 2) / unit;
        long whole = hundredths / 100;
        long frac = hundredths % 100;
        if (frac == 0) {
            return Long.toString(whole);
        }
        String fraction = frac % 10 == 0 ? Long.toString(frac / 10) : String.format("%02d", frac);
        return whole + "," + fraction;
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
