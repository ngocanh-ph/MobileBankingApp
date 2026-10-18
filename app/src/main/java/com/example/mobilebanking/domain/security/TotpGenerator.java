package com.example.mobilebanking.domain.security;

import androidx.annotation.NonNull;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Mã dùng một lần theo thời gian kiểu RFC 6238 (HMAC-SHA1, cắt động theo RFC 4226) để màn Quản lý Smart OTP hiển thị mã
 * và đếm ngược 30 giây (Figma). Mức mock: khóa dẫn xuất từ người dùng và thiết bị, chưa nằm trong Android Keystore.
 */
public final class TotpGenerator {

    public static final int STEP_SECONDS = 30;

    private TotpGenerator() {
    }

    @NonNull
    public static String generate(@NonNull byte[] secret, long unixSeconds, int digits) {
        long counter = unixSeconds / STEP_SECONDS;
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
            String code = Long.toString(binary % modulus);
            StringBuilder padded = new StringBuilder();
            for (int i = code.length(); i < digits; i++) {
                padded.append('0');
            }
            return padded.append(code).toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA1 không khả dụng", e);
        }
    }

    /** Số giây còn lại của bước hiện tại (1 đến 30). */
    public static int secondsRemaining(long unixSeconds) {
        return STEP_SECONDS - (int) (unixSeconds % STEP_SECONDS);
    }
}
