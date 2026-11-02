package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Băm PIN bằng PBKDF2-HMAC-SHA256 với salt ngẫu nhiên 16 byte (PIN 6 số chỉ có 10^6 khả năng nên phải băm chậm, kèm
 * khóa tạm khi sai). Chuỗi lưu: {@code pbkdf2-sha256$<số vòng>$<salt Base64>$<băm Base64>}; so sánh hằng thời gian.
 * Chuỗi lạ, hỏng hoặc số vòng vô lý đều bị coi là không khớp (không ném lỗi).
 */
public final class PinHasher {

    public static final int DEFAULT_ITERATIONS = 120_000;
    private static final String PREFIX = "pbkdf2-sha256";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final int MAX_ITERATIONS = 2_000_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final int iterations;

    public PinHasher() {
        this(DEFAULT_ITERATIONS);
    }

    /** Số vòng nhỏ hơn chỉ dùng trong test cho nhanh. */
    public PinHasher(int iterations) {
        if (iterations < 1 || iterations > MAX_ITERATIONS) {
            throw new IllegalArgumentException("Số vòng PBKDF2 không hợp lệ: " + iterations);
        }
        this.iterations = iterations;
    }

    @NonNull
    public String hash(@NonNull String pin) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = derive(pin, salt, iterations);
        Base64.Encoder encoder = Base64.getEncoder();
        return PREFIX + "$" + iterations + "$" + encoder.encodeToString(salt) + "$" + encoder.encodeToString(hash);
    }

    /** PIN khớp chuỗi đã lưu (dùng số vòng ghi trong chuỗi nên đổi mặc định không làm hỏng PIN cũ). */
    public boolean matches(@NonNull String pin, @Nullable String stored) {
        if (stored == null) {
            return false;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int rounds = Integer.parseInt(parts[1]);
            if (rounds < 1 || rounds > MAX_ITERATIONS) {
                return false;
            }
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[2]);
            byte[] expected = decoder.decode(parts[3]);
            if (salt.length != SALT_BYTES || expected.length != HASH_BYTES) {
                return false;
            }
            return MessageDigest.isEqual(expected, derive(pin, salt, rounds));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @NonNull
    private static byte[] derive(@NonNull String pin, @NonNull byte[] salt, int rounds) {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, rounds, HASH_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 không khả dụng", e);
        } finally {
            spec.clearPassword();
        }
    }
}
