package com.example.mobilebanking.testing;

import com.example.mobilebanking.domain.model.banking.SpendingCategory;
import com.example.mobilebanking.domain.model.banking.StatsReport;
import com.example.mobilebanking.domain.usecase.banking.StatsUseCase;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.domain.rules.banking.TransactionHistory;
import com.example.mobilebanking.domain.model.banking.MonthlySummary;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.banking.Statement;
import com.example.mobilebanking.domain.rules.banking.StatementBuilder;

import org.junit.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Thống kê, sao kê và lịch sử: mọi số tính từ danh sách giao dịch. */
public class StatsAndStatementTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String A = "3344345334";
    private static final String B = "7788120944";
    private static final String OTHER = "1122334455";
    private static final Set<String> OWN = new HashSet<>(Arrays.asList(A, B));
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 18);
    private final StatsUseCase stats = new StatsUseCase(Clock.fixed(TODAY.atTime(9, 0).atZone(VN).toInstant(), VN));

    private static Transaction tx(String id, String account, Transaction.Type type, Transaction.Direction dir,
                                  long amount, long fee, LocalDate day, int hour, Long balanceAfter) {
        Transaction.Builder builder = new Transaction.Builder(id, account, type, dir, "GD " + id, amount,
                Transaction.Status.SUCCESS, day.atTime(hour, 0).atZone(VN).toInstant())
                .fee(fee).refCode("MAV" + id);
        if (balanceAfter != null) {
            builder.fromBalanceAfter(dir == Transaction.Direction.OUT ? balanceAfter : null)
                    .toBalanceAfter(dir == Transaction.Direction.IN ? balanceAfter : null);
        }
        return builder.build();
    }

    private static Transaction out(String id, Transaction.Type type, long amount, LocalDate day) {
        return tx(id, A, type, Transaction.Direction.OUT, amount, 0, day, 10, null);
    }

    private static Transaction in(String id, Transaction.Type type, long amount, LocalDate day) {
        return tx(id, A, type, Transaction.Direction.IN, amount, 0, day, 10, null);
    }

    private static LocalDate d(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    // ---- Thống kê ----

    @Test
    public void stats_incomeExpenseAndCategoriesComeFromTransactions() {
        List<Transaction> list = Arrays.asList(
                in("i1", Transaction.Type.DEPOSIT, 8_000_000L, d(10, 1)),
                in("i2", Transaction.Type.TRANSFER_INTERNAL, 5_500_000L, d(10, 7)),
                out("o1", Transaction.Type.TRANSFER_INTERNAL, 2_000_000L, d(10, 8)),
                out("o2", Transaction.Type.BILL_PAYMENT, 842_000L, d(10, 5)),
                out("o3", Transaction.Type.TOPUP, 100_000L, d(10, 3)),
                out("o4", Transaction.Type.CHECKOUT, 190_000L, d(10, 1)),
                out("old", Transaction.Type.BILL_PAYMENT, 999_999L, d(9, 30))); // tháng khác
        StatsReport report = stats.report(OWN, list, stats.period(StatsUseCase.PeriodOption.THIS_MONTH));

        assertEquals(13_500_000L, report.getIncome());
        assertEquals(3_132_000L, report.getExpense());
        List<StatsReport.CategoryShare> shares = report.getCategories();
        assertEquals(SpendingCategory.TRANSFER, shares.get(0).getCategory());
        assertEquals(2_000_000L, shares.get(0).getAmount());
        assertEquals(SpendingCategory.BILL, shares.get(1).getCategory());
        assertEquals(4, shares.size() - 0);
        int sum = 0;
        for (StatsReport.CategoryShare share : shares) {
            sum += share.getPercent();
        }
        assertEquals(100, sum);
        assertEquals(64, shares.get(0).getPercent()); // 2.000.000 / 3.132.000 = 63,9%
    }

    @Test
    public void stats_feeCountsAsExpense_failedAndOtherAccountsIgnored() {
        Transaction withFee = tx("f1", A, Transaction.Type.TRANSFER_EXTERNAL, Transaction.Direction.OUT, 1_000_000L,
                1_100L, d(10, 2), 10, null);
        Transaction failed = new Transaction.Builder("x1", A, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.OUT, "lỗi", 5_000_000L, Transaction.Status.FAILED,
                d(10, 2).atTime(10, 0).atZone(VN).toInstant()).build();
        Transaction foreign = tx("z1", OTHER, Transaction.Type.TRANSFER_INTERNAL, Transaction.Direction.OUT,
                7_000_000L, 0, d(10, 2), 10, null);
        StatsReport report = stats.report(OWN, Arrays.asList(withFee, failed, foreign),
                stats.period(StatsUseCase.PeriodOption.THIS_MONTH));
        assertEquals(1_001_100L, report.getExpense());
        assertEquals(0L, report.getIncome());
    }

    @Test
    public void stats_transferBetweenOwnAccounts_isNeitherIncomeNorExpense() {
        Transaction outSide = new Transaction.Builder("self-out", A, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.OUT, "sang TK phụ", 3_000_000L, Transaction.Status.SUCCESS,
                d(10, 4).atTime(9, 0).atZone(VN).toInstant()).txnId("self").build();
        Transaction inSide = new Transaction.Builder("self-in", B, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.IN, "từ TK chính", 3_000_000L, Transaction.Status.SUCCESS,
                d(10, 4).atTime(9, 0).atZone(VN).toInstant()).txnId("self").build();
        StatsReport report = stats.report(OWN, Arrays.asList(outSide, inSide),
                stats.period(StatsUseCase.PeriodOption.THIS_MONTH));
        assertEquals(0L, report.getIncome());
        assertEquals(0L, report.getExpense());
        assertTrue(report.getCategories().isEmpty());
        // Nhưng nếu người nhận là tài khoản ngoài thì vẫn là chi
        StatsReport external = stats.report(Collections.singleton(A), Arrays.asList(outSide, inSide),
                stats.period(StatsUseCase.PeriodOption.THIS_MONTH));
        assertEquals(3_000_000L, external.getExpense());
    }

    @Test
    public void stats_sixMonthTrend_endsAtCurrentMonthAndSplitsByMonth() {
        List<Transaction> list = Arrays.asList(
                in("a", Transaction.Type.DEPOSIT, 8_000_000L, d(5, 3)), // ngoài cửa sổ 6 tháng (T5)
                in("b", Transaction.Type.DEPOSIT, 9_000_000L, d(6, 1)),
                out("c", Transaction.Type.BILL_PAYMENT, 500_000L, d(6, 20)),
                in("d", Transaction.Type.DEPOSIT, 1_000_000L, d(10, 2)));
        List<StatsReport.MonthPoint> trend = stats.report(OWN, list,
                stats.period(StatsUseCase.PeriodOption.THIS_MONTH)).getTrend();
        assertEquals(6, trend.size());
        assertEquals(YearMonth.of(2026, 5), trend.get(0).getMonth());
        assertEquals(YearMonth.of(2026, 10), trend.get(5).getMonth());
        assertEquals(8_000_000L, trend.get(0).getIncome());
        assertEquals(9_000_000L, trend.get(1).getIncome());
        assertEquals(500_000L, trend.get(1).getExpense());
        assertEquals(0L, trend.get(2).getIncome());
        assertEquals(1_000_000L, trend.get(5).getIncome());
    }

    @Test
    public void stats_periods_lastMonthAndLastQuarter() {
        StatsUseCase.Period lastMonth = stats.period(StatsUseCase.PeriodOption.LAST_MONTH);
        assertEquals(d(9, 1), lastMonth.getFrom());
        assertEquals(d(10, 1), lastMonth.getToExclusive());
        StatsUseCase.Period quarter = stats.period(StatsUseCase.PeriodOption.LAST_QUARTER);
        assertEquals(d(7, 1), quarter.getFrom()); // Quý 3
        assertEquals(d(10, 1), quarter.getToExclusive());
        assertEquals(3, stats.lastQuarterNumber());

        List<Transaction> list = Arrays.asList(out("o1", Transaction.Type.BILL_PAYMENT, 100L, d(7, 1)),
                out("o2", Transaction.Type.BILL_PAYMENT, 200L, d(9, 30)),
                out("o3", Transaction.Type.BILL_PAYMENT, 400L, d(10, 1)));
        assertEquals(300L, stats.report(OWN, list, quarter).getExpense());
    }

    @Test
    public void stats_monthSummaryReplacesHardcodedNumbers() {
        List<Transaction> list = Arrays.asList(in("a", Transaction.Type.DEPOSIT, 5_500_000L, d(10, 7)),
                out("b", Transaction.Type.BILL_PAYMENT, 842_000L, d(10, 5)),
                out("c", Transaction.Type.BILL_PAYMENT, 1L, d(9, 5)));
        MonthlySummary summary = stats.monthSummary(OWN, list, stats.currentMonth());
        assertEquals(5_500_000L, summary.getIncome());
        assertEquals(842_000L, summary.getExpense());
        MonthlySummary empty = stats.monthSummary(OWN, Collections.<Transaction>emptyList(), stats.currentMonth());
        assertEquals(0L, empty.getIncome());
        assertEquals(0L, empty.getExpense());
    }

    @Test
    public void stats_emptyHasNoCategoriesAndZeroTotals() {
        StatsReport report = stats.report(OWN, Collections.<Transaction>emptyList(),
                stats.period(StatsUseCase.PeriodOption.THIS_MONTH));
        assertEquals(0L, report.getExpense());
        assertTrue(report.getCategories().isEmpty());
        assertEquals(6, report.getTrend().size());
    }

    @Test
    public void percentages_useLargestRemainderSoTheySumTo100() {
        List<Transaction> list = Arrays.asList(out("a", Transaction.Type.BILL_PAYMENT, 1L, d(10, 1)),
                out("b", Transaction.Type.TOPUP, 1L, d(10, 1)), out("c", Transaction.Type.CHECKOUT, 1L, d(10, 1)));
        int sum = 0;
        for (StatsReport.CategoryShare share : stats.report(OWN, list,
                stats.period(StatsUseCase.PeriodOption.THIS_MONTH)).getCategories()) {
            sum += share.getPercent();
        }
        assertEquals(100, sum); // 33 + 33 + 33 chưa đủ: phần dư lớn nhất được cộng thêm 1
    }

    @Test
    public void formatCompact_likeFigmaDonutCenter() {
        assertEquals("9,23 tr", Money.formatCompact(9_230_000L));
        assertEquals("1,5 tr", Money.formatCompact(1_500_000L));
        assertEquals("12 tr", Money.formatCompact(12_000_000L));
        assertEquals("1,2 tỷ", Money.formatCompact(1_200_000_000L));
        assertEquals("842.000 ₫", Money.formatCompact(842_000L));
        assertEquals("0 ₫", Money.formatCompact(0));
        assertEquals("9,23 tr", Money.formatCompact(-9_230_000L));
    }

    // ---- Sao kê ----

    @Test
    public void statement_openingAndClosingFromStoredBalances_matchTotals() {
        // Số dư lưu sẵn: 10.000.000 -> +8.000.000 = 18.000.000 -> -2.000.000 = 16.000.000 -> -842.000 = 15.158.000
        List<Transaction> list = Arrays.asList(
                tx("t0", A, Transaction.Type.DEPOSIT, Transaction.Direction.IN, 10_000_000L, 0, d(8, 20), 9,
                        10_000_000L),
                tx("t1", A, Transaction.Type.DEPOSIT, Transaction.Direction.IN, 8_000_000L, 0, d(10, 1), 9,
                        18_000_000L),
                tx("t2", A, Transaction.Type.TRANSFER_INTERNAL, Transaction.Direction.OUT, 2_000_000L, 0, d(10, 8),
                        9, 16_000_000L),
                tx("t3", A, Transaction.Type.BILL_PAYMENT, Transaction.Direction.OUT, 842_000L, 0, d(10, 15), 9,
                        15_158_000L));
        Statement s = StatementBuilder.build(A, 15_158_000L, list, d(10, 1), d(10, 31));
        assertEquals(10_000_000L, s.getOpeningBalance());
        assertEquals(15_158_000L, s.getClosingBalance());
        assertEquals(8_000_000L, s.getTotalIncome());
        assertEquals(2_842_000L, s.getTotalExpense());
        assertEquals(3, s.getTransactionCount());
        assertEquals(s.getClosingBalance(), s.getOpeningBalance() + s.getTotalIncome() - s.getTotalExpense());
        assertEquals(18_000_000L, s.getLines().get(0).getBalanceAfter());
        assertTrue(s.getLines().get(0).isIncoming());
        assertEquals("MAVt1", s.getLines().get(0).getRefCode());
    }

    @Test
    public void statement_missingStoredBalances_areDerivedBackwardsFromCurrentBalance() {
        List<Transaction> list = Arrays.asList(in("a", Transaction.Type.DEPOSIT, 5_000_000L, d(10, 2)),
                out("b", Transaction.Type.BILL_PAYMENT, 1_000_000L, d(10, 9)),
                out("c", Transaction.Type.BILL_PAYMENT, 500_000L, d(10, 16)));
        Statement s = StatementBuilder.build(A, 4_055_000L, list, d(10, 1), d(10, 31));
        assertEquals(4_055_000L, s.getClosingBalance());
        assertEquals(555_000L, s.getOpeningBalance()); // 4.055.000 + 500.000 + 1.000.000 - 5.000.000
        assertEquals(s.getClosingBalance(), s.getOpeningBalance() + s.getTotalIncome() - s.getTotalExpense());
    }

    @Test
    public void statement_periodInTheMiddle_usesBalanceBeforeFirstLineAsOpening() {
        List<Transaction> list = Arrays.asList(in("a", Transaction.Type.DEPOSIT, 5_000_000L, d(9, 2)),
                out("b", Transaction.Type.BILL_PAYMENT, 1_000_000L, d(10, 9)),
                out("c", Transaction.Type.BILL_PAYMENT, 500_000L, d(11, 16)));
        // Số dư hiện tại 3.500.000 (đã tính cả giao dịch tháng 11)
        Statement s = StatementBuilder.build(A, 3_500_000L, list, d(10, 1), d(10, 31));
        assertEquals(5_000_000L, s.getOpeningBalance());
        assertEquals(4_000_000L, s.getClosingBalance());
        assertEquals(1, s.getTransactionCount());
        assertEquals(1_000_000L, s.getTotalExpense());
    }

    @Test
    public void statement_emptyPeriod_openingEqualsClosingEqualsBalanceAtThatTime() {
        List<Transaction> list = Arrays.asList(in("a", Transaction.Type.DEPOSIT, 5_000_000L, d(8, 2)),
                out("b", Transaction.Type.BILL_PAYMENT, 1_000_000L, d(10, 9)));
        Statement s = StatementBuilder.build(A, 4_000_000L, list, d(9, 1), d(9, 30));
        assertEquals(0, s.getTransactionCount());
        assertEquals(5_000_000L, s.getOpeningBalance());
        assertEquals(5_000_000L, s.getClosingBalance());
        assertEquals(0L, s.getTotalIncome());
        assertEquals(0L, s.getTotalExpense());

        Statement none = StatementBuilder.build(A, 1_234_000L, Collections.<Transaction>emptyList(), d(9, 1), d(9, 30));
        assertEquals(1_234_000L, none.getOpeningBalance());
        assertEquals(1_234_000L, none.getClosingBalance());
    }

    @Test
    public void statement_periodBeforeAnyActivity_showsBalanceBeforeFirstTransaction() {
        List<Transaction> list = Arrays.asList(in("a", Transaction.Type.DEPOSIT, 5_000_000L, d(10, 2)));
        Statement s = StatementBuilder.build(A, 5_000_000L, list, d(9, 1), d(9, 30));
        assertEquals(0L, s.getOpeningBalance());
        assertEquals(0L, s.getClosingBalance());
    }

    @Test
    public void statement_expenseLinesIncludeFee_soTheBalanceAlwaysReconciles() {
        List<Transaction> list = Arrays.asList(
                tx("t1", A, Transaction.Type.DEPOSIT, Transaction.Direction.IN, 10_000_000L, 0, d(10, 1), 9,
                        10_000_000L),
                tx("t2", A, Transaction.Type.TRANSFER_EXTERNAL, Transaction.Direction.OUT, 1_000_000L, 1_100L,
                        d(10, 2), 9, 8_998_900L));
        Statement s = StatementBuilder.build(A, 8_998_900L, list, d(10, 1), d(10, 31));
        assertEquals(1_001_100L, s.getTotalExpense());
        assertEquals(0L, s.getOpeningBalance());
        assertEquals(s.getClosingBalance(), s.getOpeningBalance() + s.getTotalIncome() - s.getTotalExpense());
    }

    @Test
    public void statement_bothSidesOfAnInternalTransfer_appearOnEachAccountsStatement() {
        Transaction out = new Transaction.Builder("tr-out", A, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.OUT, "Chuyển cho B", 2_000_000L, Transaction.Status.SUCCESS,
                d(10, 8).atTime(9, 0).atZone(VN).toInstant()).txnId("tr").fromBalanceAfter(8_000_000L)
                .toBalanceAfter(3_000_000L).build();
        Transaction in = new Transaction.Builder("tr-in", B, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.IN, "Nhận từ A", 2_000_000L, Transaction.Status.SUCCESS,
                d(10, 8).atTime(9, 0).atZone(VN).toInstant()).txnId("tr").fromBalanceAfter(8_000_000L)
                .toBalanceAfter(3_000_000L).build();
        List<Transaction> all = Arrays.asList(out, in);
        Statement a = StatementBuilder.build(A, 8_000_000L, all, d(10, 1), d(10, 31));
        Statement b = StatementBuilder.build(B, 3_000_000L, all, d(10, 1), d(10, 31));
        assertEquals(1, a.getTransactionCount());
        assertEquals(2_000_000L, a.getTotalExpense());
        assertEquals(10_000_000L, a.getOpeningBalance());
        assertEquals(1, b.getTransactionCount());
        assertEquals(2_000_000L, b.getTotalIncome());
        assertEquals(1_000_000L, b.getOpeningBalance()); // dòng vào dùng toBalanceAfter, không dùng fromBalanceAfter
        assertEquals(3_000_000L, b.getClosingBalance());
    }

    @Test
    public void statement_failedTransactionsAreNotListed() {
        Transaction failed = new Transaction.Builder("x", A, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.OUT, "lỗi", 1L, Transaction.Status.FAILED,
                d(10, 2).atTime(9, 0).atZone(VN).toInstant()).build();
        Statement s = StatementBuilder.build(A, 100L, Collections.singletonList(failed), d(10, 1), d(10, 31));
        assertEquals(0, s.getTransactionCount());
    }

    // ---- Lịch sử ----

    @Test
    public void history_filtersByTypeRangeAndQuery_newestFirst() {
        List<Transaction> all = new ArrayList<>(Arrays.asList(
                out("e1", Transaction.Type.BILL_PAYMENT, 842_000L, d(10, 5)),
                in("e2", Transaction.Type.TRANSFER_INTERNAL, 5_500_000L, d(10, 7)),
                out("e3", Transaction.Type.TRANSFER_INTERNAL, 2_000_000L, d(10, 8)),
                out("e4", Transaction.Type.TOPUP, 100_000L, d(9, 3))));
        List<Transaction> everything = TransactionHistory.filter(all, TransactionHistory.TypeFilter.ALL,
                TransactionHistory.RangeFilter.ALL, "", TODAY);
        assertEquals("e3", everything.get(0).getId());
        assertEquals("e4", everything.get(3).getId());

        assertEquals(2, TransactionHistory.filter(all, TransactionHistory.TypeFilter.OUTGOING,
                TransactionHistory.RangeFilter.THIS_MONTH, "", TODAY).size());
        assertEquals(1, TransactionHistory.filter(all, TransactionHistory.TypeFilter.INCOMING,
                TransactionHistory.RangeFilter.ALL, "", TODAY).size());
        assertEquals(1, TransactionHistory.filter(all, TransactionHistory.TypeFilter.BILLS,
                TransactionHistory.RangeFilter.ALL, "", TODAY).size());
        assertEquals(3, TransactionHistory.filter(all, TransactionHistory.TypeFilter.ALL,
                TransactionHistory.RangeFilter.LAST_30_DAYS, "", TODAY).size() + 0);
        assertEquals(0, TransactionHistory.filter(all, TransactionHistory.TypeFilter.ALL,
                TransactionHistory.RangeFilter.LAST_7_DAYS, "", TODAY).size() - 0);
        // Tìm theo nội dung (không dấu), mã tham chiếu, số tiền
        assertEquals(1, TransactionHistory.filter(all, TransactionHistory.TypeFilter.ALL,
                TransactionHistory.RangeFilter.ALL, "gd e2", TODAY).size());
        assertEquals(1, TransactionHistory.filter(all, TransactionHistory.TypeFilter.ALL,
                TransactionHistory.RangeFilter.ALL, "MAVe3", TODAY).size());
        assertEquals(1, TransactionHistory.filter(all, TransactionHistory.TypeFilter.ALL,
                TransactionHistory.RangeFilter.ALL, "842000", TODAY).size());
    }

    @Test
    public void history_groupsByDay() {
        List<Transaction> sorted = TransactionHistory.filter(Arrays.asList(
                out("a", Transaction.Type.BILL_PAYMENT, 1L, d(10, 5)),
                in("b", Transaction.Type.DEPOSIT, 2L, d(10, 5)),
                out("c", Transaction.Type.BILL_PAYMENT, 3L, d(10, 3))), TransactionHistory.TypeFilter.ALL,
                TransactionHistory.RangeFilter.ALL, "", TODAY);
        List<TransactionHistory.DayGroup> groups = TransactionHistory.groupByDay(sorted);
        assertEquals(2, groups.size());
        assertEquals(d(10, 5), groups.get(0).getDate());
        assertEquals(2, groups.get(0).getTransactions().size());
        assertEquals(d(10, 3), groups.get(1).getDate());
    }
}
