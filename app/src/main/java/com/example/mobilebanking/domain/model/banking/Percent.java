package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Định dạng lãi suất kiểu Việt Nam: dấu phẩy thập phân, bỏ số 0 thừa ("5,2%", "8,5%", "9%"). */
public final class Percent {

    private static final Locale VIETNAM = Locale.forLanguageTag("vi-VN");

    private Percent() {
    }

    /** "5,2%": tối đa 2 chữ số thập phân. */
    @NonNull
    public static String format(double percent) {
        return formatNumber(percent) + "%";
    }

    /** "5,2" không kèm dấu %, dùng khi đổ lại vào ô nhập. */
    @NonNull
    public static String formatNumber(double percent) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(VIETNAM)).format(percent);
    }

    /** Đọc số thập phân người dùng gõ, chấp nhận cả dấu phẩy lẫn dấu chấm; -1 nếu không phải số. */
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
