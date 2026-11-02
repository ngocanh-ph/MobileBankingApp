package com.example.mobilebanking.presentation.common.util;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.banking.Money;

/**
 * Định dạng số tiền khi gõ: chỉ giữ chữ số, bỏ số 0 đầu, chèn dấu chấm hàng nghìn ("12000000" thành "12.000.000")
 * và giới hạn số chữ số. Báo số tiền (long) mỗi khi thay đổi.
 */
public final class MoneyTextWatcher implements TextWatcher {

    public interface OnAmountChangedListener {
        void onAmountChanged(long amount);
    }

    private final int maxDigits;
    private final OnAmountChangedListener listener;
    private boolean editing;

    public MoneyTextWatcher(int maxDigits, @Nullable OnAmountChangedListener listener) {
        this.maxDigits = maxDigits;
        this.listener = listener;
    }

    /** Đọc số tiền từ chuỗi đã định dạng; chuỗi rỗng hoặc không có chữ số là 0. */
    public static long parse(@Nullable CharSequence text) {
        if (text == null) {
            return 0;
        }
        String digits = text.toString().replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return 0;
        }
        return Long.parseLong(digits.length() > 18 ? digits.substring(0, 18) : digits);
    }

    @NonNull
    private String normalize(@NonNull String raw) {
        String digits = raw.replaceAll("\\D", "").replaceFirst("^0+", "");
        if (digits.length() > maxDigits) {
            digits = digits.substring(0, maxDigits);
        }
        return digits.isEmpty() ? "" : Money.formatPlain(Long.parseLong(digits));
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
        String formatted = normalize(s.toString());
        if (!formatted.equals(s.toString())) {
            s.replace(0, s.length(), formatted);
        }
        editing = false;
        if (listener != null) {
            listener.onAmountChanged(parse(formatted));
        }
    }
}
