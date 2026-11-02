package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.InstallmentStatus;
import com.example.mobilebanking.domain.model.banking.LoanTerms;
import androidx.annotation.NonNull;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Niên kim: PMT = P x r / (1 - (1 + r)^-n), các kỳ trả bằng nhau. Lãi mỗi kỳ = dư nợ đầu kỳ x r, gốc = PMT - lãi.
 * Kỳ cuối trả hết dư nợ còn lại nên chênh lệch làm tròn dồn vào kỳ cuối. Lãi suất 0 thì chia đều P / n.
 */
public class AnnuityScheduler implements LoanScheduler {

    @NonNull
    @Override
    public List<Installment> generate(@NonNull LoanTerms terms) {
        int n = terms.getPeriodCount();
        BigDecimal rate = SchedulerSupport.periodRate(terms);
        BigDecimal principal = BigDecimal.valueOf(terms.getPrincipal());

        long pmt;
        if (rate.signum() == 0) {
            pmt = SchedulerSupport.round(principal.divide(BigDecimal.valueOf(n), SchedulerSupport.PRECISION));
        } else {
            // P x r / (1 - (1 + r)^-n) = P x r x (1 + r)^n / ((1 + r)^n - 1), tránh chia số rất nhỏ
            BigDecimal growth = BigDecimal.ONE.add(rate).pow(n, SchedulerSupport.PRECISION);
            BigDecimal raw = principal.multiply(rate).multiply(growth)
                    .divide(growth.subtract(BigDecimal.ONE), SchedulerSupport.PRECISION);
            pmt = SchedulerSupport.round(raw);
        }

        List<Installment> result = new ArrayList<>(n);
        long balance = terms.getPrincipal();
        for (int k = 1; k <= n; k++) {
            long interest = SchedulerSupport.round(BigDecimal.valueOf(balance).multiply(rate));
            long principalPart = k == n ? balance : Math.min(Math.max(pmt - interest, 0), balance);
            balance -= principalPart;
            result.add(new Installment(k, SchedulerSupport.dueDate(terms, k), principalPart, interest, balance,
                    InstallmentStatus.PENDING));
        }
        return Collections.unmodifiableList(result);
    }
}
