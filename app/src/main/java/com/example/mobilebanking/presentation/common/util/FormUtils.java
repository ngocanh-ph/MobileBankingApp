package com.example.mobilebanking.presentation.common.util;

import android.app.Activity;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.textfield.TextInputLayout;

/** Tiện ích nhỏ cho màn có form: đọc chữ, ẩn bàn phím, xóa lỗi của ô khi người dùng gõ lại. */
public final class FormUtils {

    private FormUtils() {
    }

    @NonNull
    public static String textOf(@NonNull TextView view) {
        CharSequence text = view.getText();
        return text == null ? "" : text.toString();
    }

    public static void hideKeyboard(@NonNull Activity activity) {
        View focus = activity.getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    /** Gọi {@code onChanged} mỗi khi chữ trong ô thay đổi. */
    public static void onTextChanged(@NonNull TextView field, @NonNull Runnable onChanged) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                onChanged.run();
            }
        });
    }

    /** Xóa lỗi của ô ngay khi người dùng gõ lại. */
    public static void clearErrorOnEdit(@NonNull TextView field, @NonNull TextInputLayout layout) {
        onTextChanged(field, () -> layout.setError(null));
    }
}
