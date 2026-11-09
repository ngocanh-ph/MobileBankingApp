package com.example.mobilebanking.presentation.common.util;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;

/** Tự chèn dấu gạch chéo khi gõ ngày: chỉ giữ chữ số, tối đa 8 số, hiển thị dạng dd/MM/yyyy. */
public final class DateTextWatcher implements TextWatcher {

    private boolean editing;

    /** "25112005" thành "25/11/2005"; chuỗi ngắn hơn được chia nhóm tương ứng ("251" thành "25/1"). */
    @NonNull
    public static String format(@NonNull CharSequence raw) {
        String digits = raw.toString().replaceAll("\\D", "");
        if (digits.length() > 8) {
            digits = digits.substring(0, 8);
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i == 2 || i == 4) {
                out.append('/');
            }
            out.append(digits.charAt(i));
        }
        return out.toString();
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (editing) {
            return;
        }
        editing = true;
        String formatted = format(s);
        if (!formatted.equals(s.toString())) {
            s.replace(0, s.length(), formatted);
        }
        editing = false;
    }
}
