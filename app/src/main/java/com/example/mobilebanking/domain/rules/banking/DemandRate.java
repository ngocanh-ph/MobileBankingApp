package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.InterestRate;
import com.example.mobilebanking.domain.repository.banking.InterestRateRepository;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.Policy;

/**
 * Lãi suất không kỳ hạn (%/năm) dùng khi tất toán sổ tiết kiệm trước hạn. Cán bộ chỉnh ở dòng "Không kỳ hạn" của màn
 * Lãi suất, lưu trong interestRates với termMonths = 0; {@link Policy#getDemandRatePercent()} chỉ là giá trị mặc định
 * khi chưa có dòng đó.
 */
public final class DemandRate {

    /** Kỳ hạn 0 trong interestRates là lãi suất không kỳ hạn. */
    public static final int TERM_MONTHS = 0;

    private DemandRate() {
    }

    public static double resolve(@NonNull InterestRateRepository rates, @NonNull Policy policy) {
        return resolve(rates, policy.getDemandRatePercent());
    }

    public static double resolve(@NonNull InterestRateRepository rates, double defaultPercent) {
        InterestRate rate = rates.find(TERM_MONTHS);
        return rate == null ? defaultPercent : rate.getAnnualRatePercent();
    }
}
