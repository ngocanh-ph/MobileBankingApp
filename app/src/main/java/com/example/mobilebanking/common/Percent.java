package com.example.mobilebanking.common;

import androidx.annotation.NonNull;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Định dạng lãi suất */
public final class Percent {

    private static final Locale VIETNAM = Locale.forLanguageTag("vi-VN");

    private Percent() {
    }

    @NonNull
    public static String format(double percent) {
        return formatNumber(percent) + "%";
    }

    @NonNull
    public static String formatNumber(double percent) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(VIETNAM)).format(percent);
    }

    public static double parse(@NonNull CharSequence text) {
        String normalized = text.toString().trim().replace(',', '.');
        if (normalized.isEmpty()) {
            return -1;
        }
        try {
            double value = Double.parseDouble(normalized);
            return Double.isNaN(value) || Double.isInfinite(value) ? -1 : value;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
