package com.example.mobilebanking.data.banking;

import androidx.annotation.NonNull;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Ký và nối tham số theo cách VNPay: bỏ {@code vnp_SecureHash}/{@code vnp_SecureHashType} và giá trị rỗng, sắp xếp
 * tham số theo tên, nối "tên=giá trị" (giá trị URL-encode ASCII) bằng "&amp;", rồi HMAC SHA512 bằng hashSecret, in hex
 * chữ thường. Thuần Java.
 */
public final class VnPaySigner {

    public static final String SECURE_HASH = "vnp_SecureHash";
    public static final String SECURE_HASH_TYPE = "vnp_SecureHashType";

    private VnPaySigner() {
    }

    /** Chuỗi dữ liệu đem ký: các tham số vnp_ đã lọc, sắp xếp và mã hóa. */
    @NonNull
    public static String hashData(@NonNull Map<String, String> params) {
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String name = entry.getKey();
            String value = entry.getValue();
            if (name.startsWith("vnp_") && !SECURE_HASH.equals(name) && !SECURE_HASH_TYPE.equals(name)
                    && value != null && !value.isEmpty()) {
                names.add(name);
            }
        }
        Collections.sort(names);
        StringBuilder data = new StringBuilder();
        for (String name : names) {
            if (data.length() > 0) {
                data.append('&');
            }
            data.append(name).append('=').append(encode(params.get(name)));
        }
        return data.toString();
    }

    @NonNull
    public static String sign(@NonNull String secret, @NonNull Map<String, String> params) {
        return hmacSha512(secret, hashData(params));
    }

    @NonNull
    public static String hmacSha512(@NonNull String secret, @NonNull String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] digest = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Không ký được HMAC SHA512", e);
        }
    }

    @NonNull
    public static String encode(@NonNull String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.US_ASCII.name());
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** So sánh chữ ký không phân biệt hoa thường, thời gian không phụ thuộc vị trí khác biệt. */
    public static boolean matches(@NonNull String expected, @NonNull String actual) {
        return java.security.MessageDigest.isEqual(
                expected.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8),
                actual.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }
}
