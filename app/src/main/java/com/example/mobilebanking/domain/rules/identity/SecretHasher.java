package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Băm mật khẩu và PIN: SHA-256 với salt ngẫu nhiên 16 byte, lưu Base64(salt + hash), so sánh hằng thời gian. KHÔNG bao
 * giờ lưu bản rõ. Mức mock; bản thật dùng Firebase Auth (mật khẩu) và Android Keystore (khóa Smart OTP), xem BACKLOG.
 */
public final class SecretHasher {

    private static final int SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecretHasher() {
    }

    @NonNull
    public static String hash(@NonNull String secret) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = digest(salt, secret);
        byte[] out = new byte[salt.length + hash.length];
        System.arraycopy(salt, 0, out, 0, salt.length);
        System.arraycopy(hash, 0, out, salt.length, hash.length);
        return Base64.getEncoder().encodeToString(out);
    }

    public static boolean matches(@NonNull String secret, @Nullable String stored) {
        if (stored == null) {
            return false;
        }
        byte[] data;
        try {
            data = Base64.getDecoder().decode(stored);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (data.length <= SALT_BYTES) {
            return false;
        }
        byte[] salt = new byte[SALT_BYTES];
        System.arraycopy(data, 0, salt, 0, SALT_BYTES);
        byte[] expected = new byte[data.length - SALT_BYTES];
        System.arraycopy(data, SALT_BYTES, expected, 0, expected.length);
        return MessageDigest.isEqual(expected, digest(salt, secret));
    }

    private static byte[] digest(byte[] salt, String secret) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            return digest.digest(secret.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 không khả dụng", e);
        }
    }
}
