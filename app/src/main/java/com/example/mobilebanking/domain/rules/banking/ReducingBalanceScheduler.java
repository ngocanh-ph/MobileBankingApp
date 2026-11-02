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
 * Dư nợ giảm dần: gốc mỗi kỳ = P / n; lãi kỳ k = dư nợ đầu kỳ x lãi suất kỳ. Kỳ cuối trả hết dư nợ còn lại
 * nên tổng gốc đúng bằng P dù các kỳ trước làm tròn.
 */
public class ReducingBalanceScheduler implements LoanScheduler {

    @NonNull
    @Override
    public List<Installment> generate(@NonNull LoanTerms terms) {
        int n = terms.getPeriodCount();
        BigDecimal rate = SchedulerSupport.periodRate(terms);
        long evenPrincipal = SchedulerSupport.round(
                BigDecimal.valueOf(terms.getPrincipal()).divide(BigDecimal.valueOf(n), SchedulerSupport.PRECISION));

        List<Installment> result = new ArrayList<>(n);
        long balance = terms.getPrincipal();
        for (int k = 1; k <= n; k++) {
            long interest = SchedulerSupport.round(BigDecimal.valueOf(balance).multiply(rate));
            long principalPart = k == n ? balance : Math.min(evenPrincipal, balance);
            balance -= principalPart;
            result.add(new Installment(k, SchedulerSupport.dueDate(terms, k), principalPart, interest, balance,
                    InstallmentStatus.PENDING));
        }
        return Collections.unmodifiableList(result);
    }
}
