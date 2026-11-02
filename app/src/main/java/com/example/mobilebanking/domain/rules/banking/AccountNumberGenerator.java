package com.example.mobilebanking.domain.rules.banking;

import androidx.annotation.NonNull;

import java.util.Random;
import java.util.function.Predicate;

/**
 * Sinh số tài khoản nội bộ 10 chữ số, duy nhất (Product Definition mục 5). Chữ số đầu khác 0 để không mất số 0 khi
 * khách đọc hoặc nhập. Kiểm tra trùng bằng {@code isTaken}; trùng thì sinh lại.
 */
public final class AccountNumberGenerator {

    private static final int MAX_ATTEMPTS = 100;

    private AccountNumberGenerator() {
    }

    @NonNull
    public static String generate(@NonNull Random random, @NonNull Predicate<String> isTaken) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = candidate(random);
            if (!isTaken.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Không sinh được số tài khoản chưa trùng sau " + MAX_ATTEMPTS + " lần");
    }

    @NonNull
    private static String candidate(@NonNull Random random) {
        StringBuilder number = new StringBuilder(AccountNumberRule.INTERNAL_LENGTH);
        number.append(1 + random.nextInt(9));
        for (int i = 1; i < AccountNumberRule.INTERNAL_LENGTH; i++) {
            number.append(random.nextInt(10));
        }
        return number.toString();
    }
}
