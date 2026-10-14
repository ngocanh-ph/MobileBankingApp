package com.example.mobilebanking.ui.dialog;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.mobilebanking.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Hộp thoại xác nhận đăng xuất (Hủy / Đăng xuất), dùng ở màn Cá nhân và trang cán bộ. */
public final class LogoutConfirmDialog {

    private LogoutConfirmDialog() {
    }

    /** Chỉ gọi {@code onConfirm} khi người dùng bấm "Đăng xuất"; "Hủy" chỉ đóng hộp thoại. */
    public static void show(@NonNull Context context, @NonNull Runnable onConfirm) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.logout_dialog_title)
                .setMessage(R.string.logout_dialog_message)
                .setNegativeButton(R.string.logout_dialog_cancel, null)
                .setPositiveButton(R.string.logout_dialog_confirm, (dialog, which) -> onConfirm.run())
                .show();
    }
}
