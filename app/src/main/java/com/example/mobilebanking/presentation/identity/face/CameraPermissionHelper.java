package com.example.mobilebanking.presentation.identity.face;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.mobilebanking.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Xin quyền CAMERA lúc chạy. Luôn giải thích lý do bằng tiếng Việt trước khi hệ thống hỏi; bị từ chối vĩnh viễn thì
 * hướng dẫn mở Cài đặt. Tạo trong {@code onCreate} của Fragment (đăng ký launcher phải trước khi Fragment STARTED).
 */
public final class CameraPermissionHelper {

    private final Fragment fragment;
    private final ActivityResultLauncher<String> launcher;
    private Runnable onGranted;
    private Runnable onDenied;

    public CameraPermissionHelper(@NonNull Fragment fragment) {
        this.fragment = fragment;
        this.launcher = fragment.registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                granted -> {
                    Runnable next = granted ? onGranted : onDenied;
                    if (!granted && !fragment.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                        showOpenSettings();
                    }
                    if (next != null) {
                        next.run();
                    }
                });
    }

    private boolean hasPermission() {
        return ContextCompat.checkSelfPermission(fragment.requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Có quyền thì chạy {@code granted}; chưa có thì giải thích rồi xin; từ chối thì chạy {@code denied}. */
    public void ensure(@NonNull Runnable granted, @NonNull Runnable denied) {
        this.onGranted = granted;
        this.onDenied = denied;
        if (hasPermission()) {
            granted.run();
            return;
        }
        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle(R.string.camera_perm_title)
                .setMessage(R.string.camera_perm_message)
                .setNegativeButton(R.string.camera_perm_cancel, (d, w) -> denied.run())
                .setPositiveButton(R.string.camera_perm_allow, (d, w) -> launcher.launch(Manifest.permission.CAMERA))
                .setCancelable(false)
                .show();
    }

    private void showOpenSettings() {
        if (!fragment.isAdded()) {
            return;
        }
        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle(R.string.camera_perm_denied_title)
                .setMessage(R.string.camera_perm_denied_message)
                .setNegativeButton(R.string.camera_perm_cancel, null)
                .setPositiveButton(R.string.camera_perm_open_settings, (d, w) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", fragment.requireContext().getPackageName(), null));
                    fragment.startActivity(intent);
                })
                .show();
    }
}
