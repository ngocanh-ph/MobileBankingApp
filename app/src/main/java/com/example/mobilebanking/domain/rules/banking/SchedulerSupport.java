package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.LoanTerms;
import com.example.mobilebanking.domain.model.banking.RepaymentFrequency;
import androidx.annotation.NonNull;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Phép tính dùng chung cho các scheduler: lãi suất mỗi kỳ, ngày đến hạn, làm tròn tiền. */
final class SchedulerSupport {

    /** Đủ chính xác cho (1 + r)^n với n tới vài trăm kỳ, sai số xa dưới 1 đồng. */
    static final MathContext PRECISION = new MathContext(40, RoundingMode.HALF_UP);

    private SchedulerSupport() {
    }

    /** Lãi suất mỗi kỳ r = lãi năm (%) / 100 / số kỳ mỗi năm. */
    @NonNull
    static BigDecimal periodRate(@NonNull LoanTerms terms) {
        return BigDecimal.valueOf(terms.getAnnualRatePercent())
                .divide(BigDecimal.valueOf(100L * terms.getFrequency().getPeriodsPerYear()), PRECISION);
    }

    /** Ngày đến hạn kỳ thứ k: cộng k tháng (hoặc k x 2 tuần) từ ngày bắt đầu, không cộng dồn để khỏi trôi ngày. */
    @NonNull
    static LocalDate dueDate(@NonNull LoanTerms terms, int k) {
        return terms.getFrequency() == RepaymentFrequency.MONTHLY
                ? terms.getStartDate().plusMonths(k)
                : terms.getStartDate().plusWeeks(2L * k);
    }

    static long round(@NonNull BigDecimal value) {
        return value.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
