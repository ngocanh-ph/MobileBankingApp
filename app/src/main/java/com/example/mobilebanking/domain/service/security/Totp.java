package com.example.mobilebanking.domain.service.security;

import androidx.annotation.NonNull;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Mật khẩu dùng một lần theo thời gian, RFC 6238 (TOTP) trên nền RFC 4226 (HOTP): HMAC-SHA1, mặc định 6 chữ số, bước 30
 * giây. Thuần Java nên test được bằng test vector của RFC. {@link #verify} nhận mã của bước hiện tại và +-{@value #DEFAULT_WINDOW}
 * bước kề (lệch đồng hồ), so sánh hằng thời gian.
 */
public final class Totp {

    public static final int STEP_SECONDS = 30;
    public static final int DEFAULT_DIGITS = 6;
    public static final int DEFAULT_WINDOW = 1;
    /** Độ dài secret của app: 20 byte (160 bit) như khuyến nghị của RFC 4226 cho HMAC-SHA1. */
    public static final int SECRET_BYTES = 20;

    private Totp() {
    }

    /** Số bước 30 giây tính từ epoch của một thời điểm. */
    public static long counterOf(long unixSeconds) {
        return Math.floorDiv(unixSeconds, STEP_SECONDS);
    }

    /** Mã của thời điểm {@code unixSeconds}. */
    @NonNull
    public static String generate(@NonNull byte[] secret, long unixSeconds, int digits) {
        return generateForCounter(secret, counterOf(unixSeconds), digits);
    }

    @NonNull
    public static String generate(@NonNull byte[] secret, long unixSeconds) {
        return generate(secret, unixSeconds, DEFAULT_DIGITS);
    }

    /** Mã của một bước cụ thể (HOTP, RFC 4226: cắt động rồi lấy phần dư). */
    @NonNull
    public static String generateForCounter(@NonNull byte[] secret, long counter, int digits) {
        if (digits < 1 || digits > 9) {
            throw new IllegalArgumentException("Số chữ số phải từ 1 đến 9: " + digits);
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array());
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24) | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8) | (hash[offset + 3] & 0xFF);
            long modulus = 1;
            for (int i = 0; i < digits; i++) {
                modulus *= 10;
            }
            StringBuilder code = new StringBuilder(Long.toString(binary % modulus));
            while (code.length() < digits) {
                code.insert(0, '0');
            }
            return code.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA1 không khả dụng", e);
        }
    }

    /**
     * Mã có hợp lệ tại thời điểm {@code unixSeconds} không: khớp bước hiện tại hoặc lệch tối đa {@code window} bước về
     * hai phía. Duyệt đủ mọi bước và so sánh hằng thời gian để thời gian xử lý không lộ bước nào khớp.
     */
    public static boolean verify(@NonNull byte[] secret, @NonNull String code, long unixSeconds, int window) {
        if (window < 0 || code.length() < 1 || code.length() > 9) {
            return false;
        }
        long counter = counterOf(unixSeconds);
        byte[] given = code.getBytes(StandardCharsets.UTF_8);
        boolean matched = false;
        for (long step = counter - window; step <= counter + window; step++) {
            byte[] expected = generateForCounter(secret, step, code.length()).getBytes(StandardCharsets.UTF_8);
            matched |= MessageDigest.isEqual(expected, given);
        }
        return matched;
    }

    public static boolean verify(@NonNull byte[] secret, @NonNull String code, long unixSeconds) {
        return verify(secret, code, unixSeconds, DEFAULT_WINDOW);
    }

    /** Số giây còn lại của bước hiện tại (1 đến 30). */
    public static int secondsRemaining(long unixSeconds) {
        return STEP_SECONDS - (int) Math.floorMod(unixSeconds, (long) STEP_SECONDS);
    }
}
