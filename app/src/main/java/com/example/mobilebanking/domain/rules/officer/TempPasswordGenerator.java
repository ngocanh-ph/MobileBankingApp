package com.example.mobilebanking.domain.rules.officer;

import androidx.annotation.NonNull;

import java.util.Random;

/**
 * Sinh mật khẩu tạm cho khách mới ("Mav@7Q2xk"): tiền tố cố định, 5 ký tự ngẫu nhiên bỏ các ký tự dễ nhầm
 * (0/O, 1/l/I), đảm bảo có ít nhất một chữ số. Truyền SecureRandom khi dùng thật.
 */
public final class TempPasswordGenerator {

    public static final String PREFIX = "Mav@";
    public static final int RANDOM_LENGTH = 5;

    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String ALPHABET = LETTERS + DIGITS;

    private TempPasswordGenerator() {
    }

    @NonNull
    public static String generate(@NonNull Random random) {
        char[] tail = new char[RANDOM_LENGTH];
        for (int i = 0; i < tail.length; i++) {
            tail[i] = ALPHABET.charAt(random.nextInt(ALPHABET.length()));
        }
        tail[random.nextInt(tail.length)] = DIGITS.charAt(random.nextInt(DIGITS.length()));
        return PREFIX + new String(tail);
    }
}
