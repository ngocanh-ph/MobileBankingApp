package com.example.mobilebanking.presentation.common.util;

import androidx.annotation.NonNull;

/**
 * Đọc số tiền thành chữ tiếng Việt cho dòng "Bằng chữ" (Figma: Chuyển tiền): 2.000.000 thành "Hai triệu đồng".
 * Theo cách đọc ngân hàng: "mốt" sau hàng chục, "lăm" sau hàng chục, "lẻ" khi hàng chục bằng không, nhóm ba chữ số giữa
 * bị trống thì bỏ qua. Thuần Java.
 */
public final class MoneyWords {

    private static final String[] DIGITS = {"không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"};
    private static final String[] UNITS = {"", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ"};

    private MoneyWords() {
    }

    /** Số tiền (VND, không âm) thành chữ, viết hoa chữ đầu và kết thúc bằng "đồng". Số âm coi như 0. */
    @NonNull
    public static String toWords(long amount) {
        if (amount <= 0) {
            return "Không đồng";
        }
        int[] groups = new int[UNITS.length];
        int count = 0;
        long rest = amount;
        while (rest > 0 && count < groups.length) {
            groups[count++] = (int) (rest % 1000);
            rest /= 1000;
        }
        StringBuilder out = new StringBuilder();
        for (int i = count - 1; i >= 0; i--) {
            if (groups[i] == 0) {
                continue;
            }
            boolean leading = out.length() == 0;
            if (!leading) {
                out.append(' ');
            }
            out.append(readGroup(groups[i], leading));
            if (!UNITS[i].isEmpty()) {
                out.append(' ').append(UNITS[i]);
            }
        }
        String text = out.toString();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1) + " đồng";
    }

    private static String readGroup(int n, boolean leading) {
        int hundreds = n / 100;
        int tens = (n / 10) % 10;
        int units = n % 10;
        StringBuilder out = new StringBuilder();
        boolean readHundreds = hundreds > 0 || !leading;
        if (readHundreds) {
            out.append(DIGITS[hundreds]).append(" trăm");
        }
        if (tens > 1) {
            append(out, DIGITS[tens] + " mươi");
        } else if (tens == 1) {
            append(out, "mười");
        } else if (units > 0 && readHundreds) {
            append(out, "lẻ");
        }
        if (units > 0) {
            String word;
            if (units == 1 && tens > 1) {
                word = "mốt";
            } else if (units == 5 && tens > 0) {
                word = "lăm";
            } else {
                word = DIGITS[units];
            }
            append(out, word);
        }
        return out.toString();
    }

    private static void append(StringBuilder out, String word) {
        if (out.length() > 0) {
            out.append(' ');
        }
        out.append(word);
    }
}
