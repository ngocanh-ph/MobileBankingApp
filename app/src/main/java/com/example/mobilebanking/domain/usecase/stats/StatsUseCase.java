package com.example.mobilebanking.domain.usecase.stats;

import androidx.annotation.NonNull;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.domain.model.stats.SpendingCategory;
import com.example.mobilebanking.domain.model.stats.StatsReport;
import com.example.mobilebanking.domain.model.transaction.MonthlySummary;
import com.example.mobilebanking.domain.model.transaction.Transaction;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Thống kê thu chi TÍNH TỪ DANH SÁCH GIAO DỊCH THẬT (không có số đặt cứng): tổng thu, tổng chi của một kỳ, chi theo nhóm
 * và xu hướng 6 tháng. Chỉ tính giao dịch SUCCESS của các tài khoản thuộc về khách. Chi gồm cả phí. Chuyển khoản giữa
 * hai tài khoản của chính khách (một dòng ra và một dòng vào cùng txnId) không phải thu nhập hay chi tiêu nên bị loại.
 * Tháng tính theo giờ Việt Nam. Thuần Java, test bằng JUnit.
 */
public final class StatsUseCase {

    /** Số tháng của biểu đồ xu hướng. */
    public static final int TREND_MONTHS = 6;

    /** Kỳ chọn ở màn Thống kê (Figma: Tháng 10, Tháng 9, Quý 3). */
    public enum PeriodOption { THIS_MONTH, LAST_MONTH, LAST_QUARTER }

    /** Khoảng ngày [from, toExclusive). */
    public static final class Period {
        private final LocalDate from;
        private final LocalDate toExclusive;

        Period(@NonNull LocalDate from, @NonNull LocalDate toExclusive) {
            this.from = from;
            this.toExclusive = toExclusive;
        }

        @NonNull
        public LocalDate getFrom() {
            return from;
        }

        @NonNull
        public LocalDate getToExclusive() {
            return toExclusive;
        }

        boolean contains(@NonNull LocalDate date) {
            return !date.isBefore(from) && date.isBefore(toExclusive);
        }
    }

    private final Clock clock;

    public StatsUseCase(@NonNull Clock clock) {
        this.clock = clock;
    }

    @NonNull
    public LocalDate today() {
        return DateUtils.toLocalDate(clock.instant());
    }

    /** Khoảng ngày của một lựa chọn kỳ tính từ hôm nay. */
    @NonNull
    public Period period(@NonNull PeriodOption option) {
        YearMonth thisMonth = YearMonth.from(today());
        switch (option) {
            case LAST_MONTH:
                return new Period(thisMonth.minusMonths(1).atDay(1), thisMonth.atDay(1));
            case LAST_QUARTER: {
                int quarterIndex = (thisMonth.getMonthValue() - 1) / 3; // 0..3
                LocalDate startOfThisQuarter = LocalDate.of(thisMonth.getYear(), quarterIndex * 3 + 1, 1);
                return new Period(startOfThisQuarter.minusMonths(3), startOfThisQuarter);
            }
            default:
                return new Period(thisMonth.atDay(1), thisMonth.plusMonths(1).atDay(1));
        }
    }

    /** Khoảng ngày của đúng một tháng (màn Lịch sử cho chọn tháng bất kỳ). */
    @NonNull
    public Period monthPeriod(@NonNull YearMonth month) {
        return new Period(month.atDay(1), month.plusMonths(1).atDay(1));
    }

    /** Số của quý trước (1 đến 4), để đặt nhãn "Quý 3". */
    public int lastQuarterNumber() {
        return (period(PeriodOption.LAST_QUARTER).getFrom().getMonthValue() - 1) / 3 + 1;
    }

    /** Thống kê một kỳ kèm xu hướng 6 tháng kết thúc ở tháng hiện tại. */
    @NonNull
    public StatsReport report(@NonNull Collection<String> ownAccountNumbers, @NonNull List<Transaction> transactions,
                              @NonNull Period period) {
        List<Transaction> counted = countable(ownAccountNumbers, transactions);
        long income = 0;
        long expense = 0;
        Map<SpendingCategory, Long> byCategory = new EnumMap<>(SpendingCategory.class);
        for (Transaction transaction : counted) {
            if (!period.contains(DateUtils.toLocalDate(transaction.getCreatedAt()))) {
                continue;
            }
            if (transaction.getDirection() == Transaction.Direction.IN) {
                income = Math.addExact(income, transaction.getAmount());
            } else {
                long spent = Math.addExact(transaction.getAmount(), transaction.getFee());
                expense = Math.addExact(expense, spent);
                SpendingCategory category = SpendingCategory.of(transaction.getType());
                byCategory.merge(category, spent, Math::addExact);
            }
        }
        return new StatsReport(income, expense, shares(byCategory, expense), trend(counted));
    }

    /** Thu và chi của một tháng (thay cho số đặt cứng ở Home và Chi tiết tài khoản). */
    @NonNull
    public MonthlySummary monthSummary(@NonNull Collection<String> ownAccountNumbers,
                                       @NonNull List<Transaction> transactions, @NonNull YearMonth month) {
        long income = 0;
        long expense = 0;
        for (Transaction transaction : countable(ownAccountNumbers, transactions)) {
            if (!YearMonth.from(DateUtils.toLocalDate(transaction.getCreatedAt())).equals(month)) {
                continue;
            }
            if (transaction.getDirection() == Transaction.Direction.IN) {
                income = Math.addExact(income, transaction.getAmount());
            } else {
                expense = Math.addExact(expense, Math.addExact(transaction.getAmount(), transaction.getFee()));
            }
        }
        return new MonthlySummary(income, expense);
    }

    /** Tháng hiện tại theo giờ Việt Nam. */
    @NonNull
    public YearMonth currentMonth() {
        return YearMonth.from(today());
    }

    private List<Transaction> countable(Collection<String> own, List<Transaction> transactions) {
        // Tìm các txnId có cả dòng ra lẫn dòng vào đều thuộc tài khoản của khách: chuyển giữa tài khoản của chính mình
        Set<String> outTxn = new HashSet<>();
        Set<String> inTxn = new HashSet<>();
        for (Transaction transaction : transactions) {
            if (!own.contains(transaction.getAccountNumber()) || transaction.getStatus() != Transaction.Status.SUCCESS) {
                continue;
            }
            (transaction.getDirection() == Transaction.Direction.OUT ? outTxn : inTxn).add(transaction.getTxnId());
        }
        Set<String> selfTransfers = new HashSet<>(outTxn);
        selfTransfers.retainAll(inTxn);
        List<Transaction> result = new ArrayList<>();
        for (Transaction transaction : transactions) {
            if (own.contains(transaction.getAccountNumber()) && transaction.getStatus() == Transaction.Status.SUCCESS
                    && !selfTransfers.contains(transaction.getTxnId())) {
                result.add(transaction);
            }
        }
        return result;
    }

    private List<StatsReport.MonthPoint> trend(List<Transaction> counted) {
        YearMonth last = currentMonth();
        List<StatsReport.MonthPoint> points = new ArrayList<>();
        for (int back = TREND_MONTHS - 1; back >= 0; back--) {
            YearMonth month = last.minusMonths(back);
            long income = 0;
            long expense = 0;
            for (Transaction transaction : counted) {
                if (!YearMonth.from(DateUtils.toLocalDate(transaction.getCreatedAt())).equals(month)) {
                    continue;
                }
                if (transaction.getDirection() == Transaction.Direction.IN) {
                    income = Math.addExact(income, transaction.getAmount());
                } else {
                    expense = Math.addExact(expense, Math.addExact(transaction.getAmount(), transaction.getFee()));
                }
            }
            points.add(new StatsReport.MonthPoint(month, income, expense));
        }
        return points;
    }

    /** Phần trăm nguyên theo phương pháp phần dư lớn nhất để tổng đúng 100. */
    private List<StatsReport.CategoryShare> shares(Map<SpendingCategory, Long> byCategory, long total) {
        List<SpendingCategory> order = new ArrayList<>(byCategory.keySet());
        order.sort(Comparator.<SpendingCategory, Long>comparing(byCategory::get).reversed()
                .thenComparing(Comparator.naturalOrder()));
        int[] percent = new int[order.size()];
        long[] remainder = new long[order.size()];
        int assigned = 0;
        for (int i = 0; i < order.size(); i++) {
            long scaled = byCategory.get(order.get(i)) * 100;
            percent[i] = (int) (scaled / total);
            remainder[i] = scaled % total;
            assigned += percent[i];
        }
        for (int left = 100 - assigned; left > 0 && !order.isEmpty(); left--) {
            int best = 0;
            for (int i = 1; i < order.size(); i++) {
                if (remainder[i] > remainder[best]) {
                    best = i;
                }
            }
            percent[best]++;
            remainder[best] = -1;
        }
        List<StatsReport.CategoryShare> shares = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            shares.add(new StatsReport.CategoryShare(order.get(i), byCategory.get(order.get(i)), percent[i]));
        }
        return shares;
    }
}
