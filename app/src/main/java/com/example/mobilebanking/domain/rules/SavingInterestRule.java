package com.example.mobilebanking.domain.rules;

import androidx.annotation.NonNull;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Lãi tiết kiệm (Product Definition mục 7): lãi = tiền gửi x lãi suất năm x số ngày / 365, làm tròn HALF_UP về đồng.
 * Không lưu mà tính lại từ công thức.
 */
public final class SavingInterestRule {

    /** Tiền gửi tối thiểu khi mở sổ tiết kiệm. */
    public static final long MIN_DEPOSIT = 1_000_000L;

    /** Gốc tối thiểu phải còn lại để duy trì sổ sau khi rút một phần (rút hết thì dùng Tất toán). */
    public static final long MIN_SAVING_BALANCE = 1_000_000L;

    /** Rút {@code amount} từ gốc {@code principal} có để lại đủ gốc tối thiểu không (không để lại gì thì là tất toán, không tính ở đây). */
    public static boolean leavesEnoughPrincipal(long principal, long amount) {
        long remaining = principal - amount;
        return remaining <= 0 || remaining >= MIN_SAVING_BALANCE;
    }

    /** Số tiền tối đa rút một phần được: gốc trừ phần phải giữ lại; 0 nghĩa là sổ chưa đủ gốc để rút một phần. */
    public static long maxPartialWithdrawal(long principal) {
        return Math.max(0, principal - MIN_SAVING_BALANCE);
    }

    private static final BigDecimal DAYS_IN_YEAR = BigDecimal.valueOf(365);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final MathContext PRECISION = new MathContext(30, RoundingMode.HALF_UP);

    private SavingInterestRule() {
    }

    /** Lãi cho {@code days} ngày; 0 nếu tiền gửi hoặc số ngày không dương. */
    public static long interest(long principal, double annualRatePercent, long days) {
        if (principal <= 0 || days <= 0 || annualRatePercent <= 0) {
            return 0;
        }
        return BigDecimal.valueOf(principal)
                .multiply(BigDecimal.valueOf(annualRatePercent))
                .multiply(BigDecimal.valueOf(days))
                .divide(HUNDRED.multiply(DAYS_IN_YEAR), PRECISION)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    /** Số ngày của kỳ hạn gửi tính từ {@code start} (tháng dương lịch, nên 6 tháng có thể là 181 đến 184 ngày). */
    public static long termDays(@NonNull LocalDate start, int termMonths) {
        return ChronoUnit.DAYS.between(start, maturityDate(start, termMonths));
    }

    @NonNull
    public static LocalDate maturityDate(@NonNull LocalDate start, int termMonths) {
        return start.plusMonths(termMonths);
    }

    /** Lãi trọn kỳ hạn tính từ ngày gửi. */
    public static long interestForTerm(long principal, double annualRatePercent, @NonNull LocalDate start,
                                       int termMonths) {
        return interest(principal, annualRatePercent, termDays(start, termMonths));
    }

    /** Lãi ước tính mỗi tháng = lãi trọn kỳ hạn chia số tháng, làm tròn HALF_UP. */
    public static long estimatedPerMonth(long principal, double annualRatePercent, @NonNull LocalDate start,
                                         int termMonths) {
        if (termMonths <= 0) {
            return 0;
        }
        long total = interestForTerm(principal, annualRatePercent, start, termMonths);
        return BigDecimal.valueOf(total)
                .divide(BigDecimal.valueOf(termMonths), PRECISION)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}
