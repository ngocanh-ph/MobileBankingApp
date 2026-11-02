package com.example.mobilebanking.presentation.common.dialog;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/** Hộp thoại chọn một mục trong danh sách ngắn (chọn khách hàng, chọn tài khoản trả nợ). */
public final class ListPickerDialog {

    public interface OnPicked {
        void onPicked(int index);
    }

    private ListPickerDialog() {
    }

    public static void show(@NonNull Context context, @StringRes int title, @NonNull List<String> labels,
                            @NonNull OnPicked onPicked) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> onPicked.onPicked(which))
                .show();
    }
}
