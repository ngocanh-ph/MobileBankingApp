package com.example.mobilebanking.presentation.identity.auth;

import android.os.SystemClock;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.FragmentActivity;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Background;
import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.security.SmartOtpBiometrics;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.databinding.DialogUnlockPinBinding;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.identity.SecretStore;
import com.example.mobilebanking.domain.model.identity.OtpCheck;
import com.example.mobilebanking.domain.usecase.identity.SmartOtpManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Arrays;

/**
 * Tự khóa khi app ở nền quá {@link #TIMEOUT_MS} (2 phút): ẩn nội dung, bật FLAG_SECURE và bắt nhập lại PIN Smart OTP hoặc
 * vân tay. Người không có Smart OTP (cán bộ) không có gì để nhập lại nên bị đăng xuất. Nhập sai PIN dùng chung bộ đếm
 * và khóa tạm với Smart OTP; khóa tài khoản thì đăng xuất.
 */
public final class AppLock {

    static final long TIMEOUT_MS = 2 * 60 * 1000L;

    /** Hành động thoát: về màn Login. */
    public interface Host {
        void onLoggedOut();
    }

    private final FragmentActivity activity;
    private final View content;
    private final Host host;
    private long stoppedAt = -1;
    @Nullable
    private AlertDialog dialog;

    public AppLock(@NonNull FragmentActivity activity, @NonNull View content, @NonNull Host host) {
        this.activity = activity;
        this.content = content;
        this.host = host;
    }

    /** Gọi ở onStop của Activity (không tính lúc xoay màn hình hoặc đổi cấu hình). */
    public void onStop(boolean changingConfigurations) {
        if (!changingConfigurations && dialog == null) {
            stoppedAt = SystemClock.elapsedRealtime();
        }
    }

    /** Gọi ở onStart: khóa nếu đã ở nền quá hạn và đang có phiên. */
    public void onStart() {
        if (stoppedAt < 0 || dialog != null) {
            return;
        }
        boolean expired = SystemClock.elapsedRealtime() - stoppedAt > TIMEOUT_MS;
        stoppedAt = -1;
        User user = ServiceLocator.authRepository().getCurrentUser();
        if (!expired || user == null) {
            return;
        }
        if (!ServiceLocator.smartOtpManager().isActive(user.getId())) {
            logout();
            return;
        }
        show(user);
    }

    private void logout() {
        ServiceLocator.authRepository().logout();
        host.onLoggedOut();
    }

    private void show(@NonNull User user) {
        content.setVisibility(View.INVISIBLE);
        SecureWindow.enable(activity);
        DialogUnlockPinBinding pin = DialogUnlockPinBinding.inflate(activity.getLayoutInflater());
        SmartOtpManager manager = ServiceLocator.smartOtpManager();
        boolean fingerprint = manager.hasBiometric(user.getId()) && SmartOtpBiometrics.isAvailable(activity);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.applock_title)
                .setMessage(R.string.applock_body)
                .setView(pin.getRoot())
                .setCancelable(false)
                .setNegativeButton(R.string.applock_logout, null)
                .setPositiveButton(R.string.unlock_pin_ok, null);
        if (fingerprint) {
            builder.setNeutralButton(R.string.applock_fingerprint, null);
        }
        AlertDialog shown = builder.create();
        dialog = shown;
        shown.show();
        shown.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
            dismiss();
            logout();
        });
        shown.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = String.valueOf(pin.etUnlockPin.getText());
            pin.etUnlockPin.setText("");
            Background.run(() -> {
                MavLock.screen("AppLock");
                return manager.unlockWithPin(user.getId(), value);
            }, unlock -> {
                byte[] secret = unlock.getSecret();
                if (secret != null) {
                    Arrays.fill(secret, (byte) 0);
                }
                OtpCheck check = unlock.getCheck();
                if (check.isOk()) {
                    dismiss();
                } else if (check.getStatus() == OtpCheck.Status.WRONG) {
                    pin.tilUnlockPin.setError(activity.getString(R.string.unlock_wrong, check.getAttemptsLeft()));
                } else if (check.getStatus() == OtpCheck.Status.ACCOUNT_LOCKED) {
                    dismiss();
                    logout();
                } else {
                    long seconds = check.getLockedFor() == null ? 0 : check.getLockedFor().getSeconds();
                    pin.tilUnlockPin.setError(activity.getString(R.string.transfer_otp_locked, seconds / 60, seconds % 60));
                }
            }, error -> pin.tilUnlockPin.setError(activity.getString(R.string.pw_service_error)));
        });
        if (fingerprint) {
            shown.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> unlockWithFingerprint(user));
            unlockWithFingerprint(user);
        }
    }

    private void unlockWithFingerprint(@NonNull User user) {
        SecretStore.Credential credential = ServiceLocator.smartOtpManager().credentialOf(user.getId());
        if (credential == null || !credential.hasBiometric()) {
            return;
        }
        SmartOtpBiometrics.unlock(activity, user.getId(), credential.getBiometricBlob(), credential.getBiometricIv(),
                R.string.applock_prompt, new SmartOtpBiometrics.UnlockCallback() {
                    @Override
                    public void onUnlocked(@NonNull byte[] secret) {
                        Arrays.fill(secret, (byte) 0);
                        dismiss();
                    }

                    @Override
                    public void onInvalidated() {
                        // Vân tay đã đổi: còn PIN
                    }

                    @Override
                    public void onFailure() {
                        // Hủy: còn PIN
                    }
                });
    }

    private void dismiss() {
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
        content.setVisibility(View.VISIBLE);
        SecureWindow.disable(activity);
    }
}
