package com.example.mobilebanking.common;

import androidx.annotation.NonNull;


public final class Money {

    public static final String CURRENCY_SYMBOL = "₫";
    public static final char MINUS = '−';

    private Money() {
    }

    @NonNull
    public static String format(long vnd) {
        String digits = Long.toString(vnd);
        boolean negative = digits.startsWith("-");
        if (negative) {
            digits = digits.substring(1);
        }
        return (negative ? String.valueOf(MINUS) : "") + group(digits) + " " + CURRENCY_SYMBOL;
    }

    @NonNull
    public static String formatPlain(long vnd) {
        String digits = Long.toString(vnd);
        boolean negative = digits.startsWith("-");
        if (negative) {
            digits = digits.substring(1);
        }
        return (negative ? String.valueOf(MINUS) : "") + group(digits);
    }

    @NonNull
    public static String formatSigned(long amount, boolean incoming) {
        String digits = Long.toString(amount);
        if (digits.startsWith("-")) {
            digits = digits.substring(1);
        }
        return (incoming ? "+" : String.valueOf(MINUS)) + group(digits) + " " + CURRENCY_SYMBOL;
    }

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
        long hundredths = (value * 100 + unit / 2) / unit;
        long whole = hundredths / 100;
        long frac = hundredths % 100;
        if (frac == 0) {
            return Long.toString(whole);
        }
        String fraction = frac % 10 == 0 ? Long.toString(frac / 10) : String.format("%02d", frac);
        return whole + "," + fraction;
    }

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
