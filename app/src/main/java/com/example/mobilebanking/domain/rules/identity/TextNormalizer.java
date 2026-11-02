package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Normalizer;
import java.util.Locale;

/** Chuẩn hóa chữ tiếng Việt để tìm kiếm và để viết nội dung chuyển khoản không dấu. Thuần Java. */
public final class TextNormalizer {

    private TextNormalizer() {
    }

    /** Bỏ dấu tiếng Việt, giữ nguyên hoa/thường: "Trần Minh Khoa" thành "Tran Minh Khoa", "Đặng" thành "Dang". */
    @NonNull
    public static String removeDiacritics(@Nullable String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D');
    }

    /** Dạng dùng để so khớp khi tìm kiếm: không dấu, chữ thường, bỏ khoảng trắng thừa. */
    @NonNull
    public static String forSearch(@Nullable String text) {
        return removeDiacritics(text).toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}
