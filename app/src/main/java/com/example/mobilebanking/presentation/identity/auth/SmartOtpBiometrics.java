package com.example.mobilebanking.presentation.identity.auth;

import com.example.mobilebanking.data.identity.DeviceId;
import android.content.Context;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.example.mobilebanking.R;

import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Mở khóa Smart OTP bằng vân tay thật (#56): secret TOTP được bọc thêm bằng một khóa AES-GCM trong Android Keystore với
 * {@code setUserAuthenticationRequired(true)} (mỗi lần dùng phải qua BiometricPrompt, CryptoObject gắn vào chính khóa đó) và
 * {@code setInvalidatedByBiometricEnrollment(true)} (thêm hoặc đổi vân tay thì khóa tự vô hiệu, phải mở bằng PIN rồi bật lại).
 * Lớp này chỉ là lớp mỏng quanh Keystore và BiometricPrompt; mọi quy tắc nằm ở SmartOtpManager nên test bằng JUnit.
 */
public final class SmartOtpBiometrics {

    private static final String TAG = "SmartOtpBiometrics";
    private static final String PROVIDER = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int TAG_BITS = 128;
    /** CryptoObject chỉ dùng được với sinh trắc mạnh (vân tay), không dùng loại yếu (một số máy mở khóa bằng mặt 2D). */
    private static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG;

    private SmartOtpBiometrics() {
    }

    /** Thiết bị có sinh trắc mạnh đã đăng ký. */
    public static boolean isAvailable(@NonNull Context context) {
        return BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /** Kết quả bọc secret bằng khóa sinh trắc: bản mã và IV để lưu cục bộ. */
    public interface EnrollCallback {
        void onEnrolled(@NonNull byte[] blob, @NonNull byte[] iv);

        void onFailure();
    }

    /** Kết quả mở khóa bằng vân tay. */
    public interface UnlockCallback {
        /** Secret đã giải mã; người nhận phải xóa mảng sau khi dùng. */
        void onUnlocked(@NonNull byte[] secret);

        /** Khóa bị vô hiệu (vân tay đã đổi) hoặc hỏng: phải mở bằng PIN rồi bật lại. */
        void onInvalidated();

        /** Người dùng hủy hoặc sai quá số lần của hệ điều hành. */
        void onFailure();
    }

    @NonNull
    private static String aliasOf(@NonNull Context context, @NonNull String userId) {
        return "mav_smart_otp_bio_" + userId + "_" + DeviceId.get(context);
    }

    /** Xóa khóa sinh trắc của người dùng (tắt công tắc, hủy kích hoạt). */
    public static void deleteKey(@NonNull Context context, @NonNull String userId) {
        try {
            KeyStore keyStore = KeyStore.getInstance(PROVIDER);
            keyStore.load(null);
            keyStore.deleteEntry(aliasOf(context, userId));
        } catch (java.io.IOException | GeneralSecurityException e) {
            Log.w(TAG, "Không xóa được khóa sinh trắc", e);
        }
    }

    @NonNull
    private static SecretKey createKey(@NonNull String alias) throws GeneralSecurityException {
        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
        generator.init(builder.build());
        return generator.generateKey();
    }

    @NonNull
    private static SecretKey existingKey(@NonNull String alias) throws GeneralSecurityException {
        try {
            KeyStore keyStore = KeyStore.getInstance(PROVIDER);
            keyStore.load(null);
            SecretKey key = (SecretKey) keyStore.getKey(alias, null);
            if (key == null) {
                throw new GeneralSecurityException("Khóa sinh trắc không tồn tại");
            }
            return key;
        } catch (java.io.IOException e) {
            throw new GeneralSecurityException(e);
        }
    }

    @NonNull
    private static BiometricPrompt.PromptInfo promptInfo(@NonNull FragmentActivity activity, @StringRes int subtitle) {
        return new BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.bio_prompt_title))
                .setSubtitle(activity.getString(subtitle))
                .setNegativeButtonText(activity.getString(R.string.bio_cancel))
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build();
    }

    /** Bọc {@code secret} bằng khóa sinh trắc mới: hiện BiometricPrompt gắn CryptoObject mã hóa; đạt mới có kết quả. */
    public static void enroll(@NonNull FragmentActivity activity, @NonNull String userId, @NonNull byte[] secret,
                              @NonNull EnrollCallback callback) {
        enroll(activity, userId, secret, R.string.bio_prompt_enable, callback);
    }

    public static void enroll(@NonNull FragmentActivity activity, @NonNull String userId, @NonNull byte[] secret,
                              @StringRes int subtitle, @NonNull EnrollCallback callback) {
        String alias = aliasOf(activity, userId);
        Cipher cipher;
        try {
            deleteKey(activity, userId);
            createKey(alias);
            cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, existingKey(alias));
        } catch (GeneralSecurityException e) {
            Log.w(TAG, "Không tạo được khóa sinh trắc", e);
            callback.onFailure();
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        try {
                            Cipher authenticated = result.getCryptoObject().getCipher();
                            byte[] blob = authenticated.doFinal(secret);
                            callback.onEnrolled(blob, authenticated.getIV());
                        } catch (GeneralSecurityException | RuntimeException e) {
                            Log.w(TAG, "Không bọc được secret bằng khóa sinh trắc", e);
                            deleteKey(activity, userId);
                            callback.onFailure();
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        deleteKey(activity, userId);
                        callback.onFailure();
                    }
                });
        prompt.authenticate(promptInfo(activity, subtitle), new BiometricPrompt.CryptoObject(cipher));
    }

    /** Mở khóa secret bằng vân tay: BiometricPrompt gắn CryptoObject giải mã đúng khóa đã tạo ở {@link #enroll}. */
    public static void unlock(@NonNull FragmentActivity activity, @NonNull String userId, @NonNull byte[] blob,
                              @NonNull byte[] iv, @NonNull UnlockCallback callback) {
        unlock(activity, userId, blob, iv, R.string.bio_prompt_unlock_otp, callback);
    }

    public static void unlock(@NonNull FragmentActivity activity, @NonNull String userId, @NonNull byte[] blob,
                              @NonNull byte[] iv, @StringRes int subtitle, @NonNull UnlockCallback callback) {
        Cipher cipher;
        try {
            cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, existingKey(aliasOf(activity, userId)), new GCMParameterSpec(TAG_BITS, iv));
        } catch (KeyPermanentlyInvalidatedException e) {
            deleteKey(activity, userId);
            callback.onInvalidated();
            return;
        } catch (GeneralSecurityException | RuntimeException e) {
            Log.w(TAG, "Khóa sinh trắc không dùng được", e);
            callback.onInvalidated();
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        try {
                            callback.onUnlocked(result.getCryptoObject().getCipher().doFinal(blob));
                        } catch (GeneralSecurityException | RuntimeException e) {
                            Log.w(TAG, "Không giải mã được secret", e);
                            callback.onInvalidated();
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        callback.onFailure();
                    }
                });
        prompt.authenticate(promptInfo(activity, subtitle), new BiometricPrompt.CryptoObject(cipher));
    }
}
