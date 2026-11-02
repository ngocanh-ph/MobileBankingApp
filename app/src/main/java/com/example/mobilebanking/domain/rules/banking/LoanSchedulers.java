package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.LoanTerms;
import com.example.mobilebanking.domain.model.banking.RepaymentMethod;
import androidx.annotation.NonNull;

import java.util.List;

/** Factory chọn {@link LoanScheduler} theo phương pháp trả nợ, kèm vài hàm tiện cho màn xem trước. */
public final class LoanSchedulers {

    private static final LoanScheduler REDUCING = new ReducingBalanceScheduler();
    private static final LoanScheduler ANNUITY = new AnnuityScheduler();

    private LoanSchedulers() {
    }

    @NonNull
    public static LoanScheduler forMethod(@NonNull RepaymentMethod method) {
        return method == RepaymentMethod.ANNUITY ? ANNUITY : REDUCING;
    }

    @NonNull
    public static List<Installment> generate(@NonNull LoanTerms terms) {
        return forMethod(terms.getMethod()).generate(terms);
    }

    /** Tổng lãi của cả lịch trả nợ. */
    public static long totalInterest(@NonNull List<Installment> schedule) {
        long total = 0;
        for (Installment installment : schedule) {
            total = Math.addExact(total, installment.getInterestPart());
        }
        return total;
    }
}
