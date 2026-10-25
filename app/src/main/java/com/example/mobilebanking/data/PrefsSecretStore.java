package com.example.mobilebanking.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.core.security.DeviceId;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.example.mobilebanking.domain.security.SecretStore;
import com.example.mobilebanking.domain.security.SecretVault;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

/**
 * Smart OTP của thiết bị này trong SharedPreferences, khóa theo người dùng và thiết bị. Chỉ giữ băm PIN, secret đã bọc bằng
 * Keystore và bộ đếm sai đã bọc bằng Keystore (sửa tay file prefs làm bộ đếm không đọc được thì bị coi là đang bị khóa; xóa
 * hẳn thì đếm lại từ đầu, giới hạn T6 đã ghi trong docs).
 */
public final class PrefsSecretStore implements SecretStore {

    private static final String PREFS = "mav_smart_otp";
    /** Dữ liệu bộ đếm bị sửa: khóa tạm thay vì cho thử tiếp. */
    private static final Duration TAMPER_LOCK = Duration.ofMinutes(15);

    private final Context context;
    private final SharedPreferences prefs;
    private final SecretVault vault;

    public PrefsSecretStore(@NonNull Context context, @NonNull SecretVault vault) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.vault = vault;
    }

    @NonNull
    private String key(@NonNull String userId, @NonNull String field) {
        return field + "_" + userId + "_" + DeviceId.get(context);
    }

    @NonNull
    private static String encode(@NonNull byte[] bytes) {
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }

    @Nullable
    private static byte[] decode(@Nullable String text) {
        if (text == null) {
            return null;
        }
        try {
            return Base64.decode(text, Base64.NO_WRAP);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    @Override
    public Credential get(@NonNull String userId) {
        String pin = prefs.getString(key(userId, "pin"), null);
        byte[] secret = decode(prefs.getString(key(userId, "secret"), null));
        if (pin == null || secret == null) {
            return null;
        }
        return new Credential(pin, secret, decode(prefs.getString(key(userId, "bio"), null)),
                decode(prefs.getString(key(userId, "bioiv"), null)));
    }

    @Override
    public void put(@NonNull String userId, @NonNull Credential credential) {
        SharedPreferences.Editor editor = prefs.edit()
                .putString(key(userId, "pin"), credential.getPinHash())
                .putString(key(userId, "secret"), encode(credential.getSealedSecret()));
        byte[] blob = credential.getBiometricBlob();
        byte[] iv = credential.getBiometricIv();
        if (blob != null && iv != null) {
            editor.putString(key(userId, "bio"), encode(blob)).putString(key(userId, "bioiv"), encode(iv));
        } else {
            editor.remove(key(userId, "bio")).remove(key(userId, "bioiv"));
        }
        editor.apply();
    }

    @Override
    public void clear(@NonNull String userId) {
        prefs.edit().remove(key(userId, "pin")).remove(key(userId, "secret")).remove(key(userId, "bio"))
                .remove(key(userId, "bioiv")).apply();
    }

    @NonNull
    @Override
    public LockoutPolicy.State getLockout(@NonNull String userId) {
        String stored = prefs.getString(key(userId, "lockout"), null);
        if (stored == null) {
            return LockoutPolicy.State.none();
        }
        byte[] sealed = decode(stored);
        byte[] plain = sealed == null ? null : vault.open(sealed);
        if (plain == null) {
            return new LockoutPolicy.State(1, Instant.now().plus(TAMPER_LOCK));
        }
        try {
            String[] parts = new String(plain, StandardCharsets.UTF_8).split("\\|");
            long until = Long.parseLong(parts[1]);
            return new LockoutPolicy.State(Integer.parseInt(parts[0]), until == 0 ? null : Instant.ofEpochMilli(until));
        } catch (RuntimeException e) {
            return new LockoutPolicy.State(1, Instant.now().plus(TAMPER_LOCK));
        }
    }

    @Override
    public void putLockout(@NonNull String userId, @NonNull LockoutPolicy.State state) {
        if (state.getFailedCount() == 0 && state.getLockedUntil() == null) {
            prefs.edit().remove(key(userId, "lockout")).apply();
            return;
        }
        long until = state.getLockedUntil() == null ? 0 : state.getLockedUntil().toEpochMilli();
        byte[] plain = (state.getFailedCount() + "|" + until).getBytes(StandardCharsets.UTF_8);
        prefs.edit().putString(key(userId, "lockout"), encode(vault.seal(plain))).apply();
    }
}
