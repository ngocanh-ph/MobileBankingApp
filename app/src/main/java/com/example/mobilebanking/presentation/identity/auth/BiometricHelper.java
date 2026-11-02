package com.example.mobilebanking.presentation.identity.auth;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.example.mobilebanking.R;

/** Bọc BiometricPrompt thật của AndroidX (vân tay hoặc khuôn mặt do hệ điều hành quản lý, app không giữ dữ liệu sinh trắc). */
public final class BiometricHelper {

    private static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_WEAK;

    private BiometricHelper() {
    }

    /** Thiết bị có phần cứng và đã đăng ký ít nhất một sinh trắc học. */
    public static boolean isAvailable(@NonNull Context context) {
        return BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /** Thiết bị có vân tay (sinh trắc mạnh) đã đăng ký: điều kiện để dùng vân tay thay khuôn mặt khi giao dịch. */
    public static boolean isFingerprintAvailable(@NonNull Context context) {
        return BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /** Xác thực vân tay (sinh trắc mạnh) cho giao dịch lớn; gọi {@code onSuccess} khi đạt, {@code onFailure} khi hủy hoặc lỗi. */
    public static void authenticateFingerprint(@NonNull FragmentActivity activity, @StringRes int subtitle,
                                               @NonNull Runnable onSuccess, @NonNull Runnable onFailure) {
        authenticate(activity, subtitle, BiometricManager.Authenticators.BIOMETRIC_STRONG, onSuccess, onFailure);
    }

    /** Hiện hộp thoại sinh trắc học; gọi {@code onSuccess} khi xác thực đạt, {@code onFailure} khi hủy hoặc lỗi. */
    public static void authenticate(@NonNull FragmentActivity activity, @StringRes int subtitle,
                                    @NonNull Runnable onSuccess, @NonNull Runnable onFailure) {
        authenticate(activity, subtitle, AUTHENTICATORS, onSuccess, onFailure);
    }

    private static void authenticate(@NonNull FragmentActivity activity, @StringRes int subtitle, int authenticators,
                                     @NonNull Runnable onSuccess, @NonNull Runnable onFailure) {
        BiometricPrompt prompt = new BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        onSuccess.run();
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        onFailure.run();
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.bio_prompt_title))
                .setSubtitle(activity.getString(subtitle))
                .setNegativeButtonText(activity.getString(R.string.bio_cancel))
                .setAllowedAuthenticators(authenticators)
                .build();
        prompt.authenticate(info);
    }

    /**
     * Người dùng gạt công tắc. Tắt thì {@code onResult(false)} ngay; bật thì phải qua BiometricPrompt thật, đạt mới
     * {@code onResult(true)}, không đạt hoặc thiết bị chưa đăng ký sinh trắc học thì {@code onResult(false)} (trả công tắc
     * về tắt) kèm thông báo.
     */
    public static void confirmToggle(@NonNull androidx.fragment.app.Fragment fragment, boolean wantEnabled,
                                     @NonNull java.util.function.Consumer<Boolean> onResult) {
        if (!wantEnabled) {
            onResult.accept(false);
            return;
        }
        Context context = fragment.requireContext();
        if (!isAvailable(context)) {
            android.widget.Toast.makeText(context, R.string.bio_none, android.widget.Toast.LENGTH_LONG).show();
            onResult.accept(false);
            return;
        }
        authenticate(fragment.requireActivity(), R.string.bio_prompt_enable, () -> onResult.accept(true), () -> {
            android.widget.Toast.makeText(context, R.string.bio_failed, android.widget.Toast.LENGTH_SHORT).show();
            onResult.accept(false);
        });
    }
}
