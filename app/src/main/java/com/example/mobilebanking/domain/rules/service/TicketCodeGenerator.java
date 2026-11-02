package com.example.mobilebanking.domain.rules.service;

import androidx.annotation.NonNull;

import java.util.Random;
import java.util.function.Predicate;

/**
 * Sinh mã vé hoặc mã đơn duy nhất ("FL-7K2QX9"): tiền tố theo loại, 6 ký tự chữ hoa và số bỏ các ký tự dễ nhầm
 * (0/O, 1/I). Kiểm tra trùng bằng {@code isTaken}; trùng thì sinh lại.
 */
public final class TicketCodeGenerator {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 6;
    private static final int MAX_ATTEMPTS = 100;

    private TicketCodeGenerator() {
    }

    @NonNull
    public static String generate(@NonNull String prefix, @NonNull Random random, @NonNull Predicate<String> isTaken) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            StringBuilder code = new StringBuilder(prefix).append('-');
            for (int i = 0; i < LENGTH; i++) {
                code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String candidate = code.toString();
            if (!isTaken.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Không sinh được mã chưa trùng sau " + MAX_ATTEMPTS + " lần");
    }
}
