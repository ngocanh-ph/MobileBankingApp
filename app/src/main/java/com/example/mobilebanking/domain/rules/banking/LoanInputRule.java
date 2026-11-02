package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.rules.identity.ValidationError;
import androidx.annotation.Nullable;

/**
 * Giới hạn nhập liệu cho khoản vay ở màn cán bộ (chặn số vô lý trước khi tạo {@code LoanTerms}). Mỗi hàm trả null
 * khi hợp lệ. Thuần Java.
 */
public final class LoanInputRule {

    public static final long MIN_PRINCIPAL = 10_000_000L;
    public static final long MAX_PRINCIPAL = 50_000_000_000L;
    public static final int MIN_YEARS = 1;
    public static final int MAX_YEARS = 30;
    public static final double MAX_RATE_PERCENT = 30;

    private LoanInputRule() {
    }

    /** {@code amount} bằng 0 nghĩa là chưa nhập. */
    @Nullable
    public static ValidationError validatePrincipal(long amount) {
        if (amount <= 0) {
            return ValidationError.EMPTY;
        }
        return amount < MIN_PRINCIPAL || amount > MAX_PRINCIPAL ? ValidationError.OUT_OF_RANGE : null;
    }

    /** {@code years} bằng 0 hoặc âm nghĩa là chưa nhập. */
    @Nullable
    public static ValidationError validateYears(int years) {
        if (years <= 0) {
            return ValidationError.EMPTY;
        }
        return years < MIN_YEARS || years > MAX_YEARS ? ValidationError.OUT_OF_RANGE : null;
    }

    /** Lãi suất %/năm phải lớn hơn 0; âm nghĩa là chưa nhập hoặc không phải số. */
    @Nullable
    public static ValidationError validateRate(double ratePercent) {
        if (ratePercent < 0) {
            return ValidationError.EMPTY;
        }
        return ratePercent == 0 || ratePercent > MAX_RATE_PERCENT ? ValidationError.OUT_OF_RANGE : null;
    }
}
