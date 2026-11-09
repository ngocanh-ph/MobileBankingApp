package com.example.mobilebanking.presentation.common.dialog;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.DialogLogoutConfirmBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Hộp thoại xác nhận đăng xuất (Figma V3: Hủy / Đăng xuất), dùng ở Home khách, màn Cá nhân và Tổng quan cán bộ. */
public final class LogoutConfirmDialog {

    private LogoutConfirmDialog() {
    }

    /** Chỉ gọi {@code onConfirm} khi người dùng bấm "Đăng xuất"; "Hủy" chỉ đóng hộp thoại. */
    public static void show(@NonNull Context context, @NonNull Runnable onConfirm) {
        DialogLogoutConfirmBinding binding = DialogLogoutConfirmBinding.inflate(LayoutInflater.from(context));
        Dialog dialog = new MaterialAlertDialogBuilder(context).setView(binding.getRoot()).create();
        binding.btnCancel.setOnClickListener(v -> dialog.dismiss());
        binding.btnConfirm.setOnClickListener(v -> {
            dialog.dismiss();
            onConfirm.run();
        });
        if (dialog.getWindow() != null) {
            // Thẻ trắng tự có nền và bo góc; chừa lề 32dp hai bên như Figma (hộp rộng 296 trên khung 360)
            int inset = context.getResources().getDimensionPixelSize(R.dimen.mav_space_2xl);
            dialog.getWindow().setBackgroundDrawable(new InsetDrawable(new ColorDrawable(Color.TRANSPARENT), inset, 0, inset, 0));
        }
        dialog.show();
    }
}
