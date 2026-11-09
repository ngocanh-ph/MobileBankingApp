package com.example.mobilebanking.presentation.feature.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import com.example.mobilebanking.R;
import com.example.mobilebanking.data.local.SmartOtpBiometrics;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Cổng đăng nhập sinh trắc (#61): token Firebase do SDK giữ, nên "gắn Keystore" nghĩa là KHÔNG mở lại phiên nếu khóa
 * Keystore chưa được mở. Khi bật, một khối nhỏ được mã hóa bằng khóa AES-GCM trong Keystore
 * ({@link SmartOtpBiometrics}: bắt buộc BiometricPrompt cho từng lần dùng, vô hiệu khi đổi vân tay); mở app chỉ được
 * vào Home khi giải mã lại đúng khối đó. Kẻ có máy mở khóa nhưng không có vân tay không thể đi qua cổng.
 */
public final class LoginGate {

    private static final String PREFS = "mav_login_gate";
    private static final byte[] MARKER = "mav-login-gate-v1".getBytes(StandardCharsets.UTF_8);

    /** true tới khi màn Login đầu tiên của tiến trình này xử lý xong: phân biệt "vừa mở app" với đăng xuất giữa phiên. */
    private static boolean coldStart = true;

    private LoginGate() {
    }

    public static synchronized boolean consumeColdStart() {
        boolean was = coldStart;
        coldStart = false;
        return was;
    }

    /** Kết quả mở cổng. */
    public interface Callback {
        void onOpened();

        /** Khóa bị vô hiệu (đổi vân tay) hoặc hỏng: cổng đã bị xóa, phải đăng nhập bằng mật khẩu. */
        void onInvalidated();

        /** Hủy hoặc sai quá số lần của hệ điều hành. */
        void onFailure();
    }

    /** Kết quả bật cổng. */
    public interface EnableCallback {
        void onEnabled();

        void onFailure();
    }

    @NonNull
    private static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @NonNull
    private static String keyId(@NonNull String phone) {
        return "login_" + phone;
    }

    public static boolean isEnrolled(@NonNull Context context, @NonNull String phone) {
        return prefs(context).getString("blob_" + phone, null) != null;
    }

    /** Bật: hiện BiometricPrompt (vân tay mạnh), đạt mới tạo khóa và lưu khối mã hóa. */
    public static void enable(@NonNull FragmentActivity activity, @NonNull String phone,
                              @NonNull EnableCallback callback) {
        if (!SmartOtpBiometrics.isAvailable(activity)) {
            callback.onFailure();
            return;
        }
        SmartOtpBiometrics.enroll(activity, keyId(phone), MARKER, R.string.bio_prompt_enable,
                new SmartOtpBiometrics.EnrollCallback() {
                    @Override
                    public void onEnrolled(@NonNull byte[] blob, @NonNull byte[] iv) {
                        prefs(activity).edit()
                                .putString("blob_" + phone, Base64.encodeToString(blob, Base64.NO_WRAP))
                                .putString("iv_" + phone, Base64.encodeToString(iv, Base64.NO_WRAP)).apply();
                        callback.onEnabled();
                    }

                    @Override
                    public void onFailure() {
                        callback.onFailure();
                    }
                });
    }

    /** Tắt: xóa khóa Keystore và khối mã hóa. */
    public static void disable(@NonNull Context context, @NonNull String phone) {
        SmartOtpBiometrics.deleteKey(context, keyId(phone));
        prefs(context).edit().remove("blob_" + phone).remove("iv_" + phone).apply();
    }

    /** Mở cổng: BiometricPrompt gắn CryptoObject giải mã khối; chỉ khi giải ra đúng khối ban đầu mới coi là đã mở. */
    public static void unlock(@NonNull FragmentActivity activity, @NonNull String phone, @NonNull Callback callback) {
        SharedPreferences prefs = prefs(activity);
        @Nullable String blob = prefs.getString("blob_" + phone, null);
        @Nullable String iv = prefs.getString("iv_" + phone, null);
        if (blob == null || iv == null) {
            callback.onInvalidated();
            return;
        }
        SmartOtpBiometrics.unlock(activity, keyId(phone), Base64.decode(blob, Base64.NO_WRAP),
                Base64.decode(iv, Base64.NO_WRAP), R.string.bio_prompt_login, new SmartOtpBiometrics.UnlockCallback() {
                    @Override
                    public void onUnlocked(@NonNull byte[] secret) {
                        boolean ok = Arrays.equals(secret, MARKER);
                        Arrays.fill(secret, (byte) 0);
                        if (ok) {
                            callback.onOpened();
                        } else {
                            disable(activity, phone);
                            callback.onInvalidated();
                        }
                    }

                    @Override
                    public void onInvalidated() {
                        disable(activity, phone);
                        callback.onInvalidated();
                    }

                    @Override
                    public void onFailure() {
                        callback.onFailure();
                    }
                });
    }
}
