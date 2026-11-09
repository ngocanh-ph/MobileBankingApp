package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.SavingTerms;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.InstallmentStatus;
import com.example.mobilebanking.domain.model.loan.LoanStatus;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.rules.InterestCalculator;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.loan.LoanSchedulers;
import com.example.mobilebanking.domain.service.saving.DemandRate;
import com.example.mobilebanking.domain.service.transaction.TransactionService;
import com.example.mobilebanking.domain.usecase.account.RefreshProductsUseCase;
import com.example.mobilebanking.domain.usecase.account.SettleMaturedSavingUseCase;
import com.example.mobilebanking.domain.usecase.loan.LoanRepaymentUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Tiết kiệm (lãi, đáo hạn lười, tất toán trước hạn) và khoản vay (trả nợ, quá hạn, nhắc nợ). */
public class SavingAndLoanUseCasesTest {

    private static final String OWNER = "cus-1";
    private static final String CHECKING = "3344345334";
    private static final String SAVING = "5566001122";
    private static final String LOAN = "9900112233";
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private final Policy policy = Policy.simulatedDefault();

    private final Fakes.FakeRates rates = new Fakes.FakeRates();
    private Fakes.FakeAccounts store;
    private TransactionService service;
    private Clock clock;

    private static Clock clockAt(LocalDate day) {
        return Clock.fixed(day.atTime(9, 0).atZone(VN).toInstant(), VN);
    }

    private void init(LocalDate today) {
        clock = clockAt(today);
        store = new Fakes.FakeAccounts();
        service = new TransactionService(store, clock, new TransferLimitRule(policy));
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 4_055_000L));
    }

    private SettleMaturedSavingUseCase savingUseCase() {
        return new SettleMaturedSavingUseCase(store, store, service, rates, clock);
    }

    private LoanRepaymentUseCase loanUseCase() {
        return new LoanRepaymentUseCase(store, store, service, clock);
    }

    // ---- Lãi theo số ngày ----

    @Test
    public void interest_followsDaysOver365_halfUp() {
        // 50.000.000 x 5,2% x 183 / 365 = 1.303.561,64 -> 1.303.562 (HALF_UP)
        LocalDate start = LocalDate.of(2026, 4, 15);
        assertEquals(183, java.time.temporal.ChronoUnit.DAYS.between(start, start.plusMonths(6)));
        assertEquals(1_303_562L, InterestCalculator.interestAtMaturity(50_000_000L, 5.2, start, 6));
        // 1 ngày, 365 ngày, 0 ngày
        assertEquals(7_123L, InterestCalculator.interestForDays(50_000_000L, 5.2, 1)); // 7.123,29
        assertEquals(2_600_000L, InterestCalculator.interestForDays(50_000_000L, 5.2, 365));
        assertEquals(0L, InterestCalculator.interestForDays(50_000_000L, 5.2, 0));
    }

    @Test
    public void interest_estimatedPerMonthIsTermInterestDividedByMonths() {
        LocalDate start = LocalDate.of(2026, 4, 15);
        assertEquals(217_260L, InterestCalculator.estimatedPerMonth(50_000_000L, 5.2, start, 6)); // 1.303.562 / 6
    }

    @Test
    public void interest_earlyWithdrawalUsesDemandRateOnDaysHeld() {
        LocalDate start = LocalDate.of(2026, 4, 15);
        LocalDate maturity = start.plusMonths(6);
        LocalDate asOf = LocalDate.of(2026, 7, 14); // đã gửi 90 ngày
        // 50.000.000 x 0,5% x 90 / 365 = 61.643,84 -> 61.644
        assertEquals(61_644L, InterestCalculator.earlyWithdrawalInterest(50_000_000L, 0.5, 5.2, start, maturity, asOf));
        // Đúng ngày đáo hạn thì tính theo lãi suất của sổ
        assertEquals(1_303_562L, InterestCalculator.earlyWithdrawalInterest(50_000_000L, 0.5, 5.2, start, maturity,
                maturity));
        // Số ngày gửi không âm và không vượt kỳ hạn
        assertEquals(0L, InterestCalculator.daysHeld(start, maturity, start.minusDays(5)));
        assertEquals(183L, InterestCalculator.daysHeld(start, maturity, maturity.plusDays(30)));
    }

    // ---- Đáo hạn lười ----

    private void seedSaving(LocalDate start, int months) {
        store.saveAccount(Account.saving(SAVING, OWNER, "Tiết kiệm 6 tháng", 50_000_000L, 5.2, months,
                start.plusMonths(months), new SavingTerms(start, CHECKING, 50_000_000L, false)));
    }

    @Test
    public void maturedSaving_paysPrincipalPlusInterestToPayoutAccount_once() {
        init(LocalDate.of(2026, 10, 15));
        seedSaving(LocalDate.of(2026, 4, 15), 6);

        List<SettleMaturedSavingUseCase.Settlement> first = savingUseCase().settleMatured(OWNER);
        assertEquals(1, first.size());
        assertEquals(1_303_562L, first.get(0).getInterest());
        long payout = 50_000_000L + 1_303_562L;
        assertEquals(4_055_000L + payout, store.findAccount(CHECKING).getBalance());

        Transaction credit = first.get(0).getTransaction();
        assertEquals(Transaction.Type.INTEREST_CREDIT, credit.getType());
        assertEquals(Transaction.Direction.IN, credit.getDirection());
        assertEquals(payout, credit.getAmount());
        assertEquals(Long.valueOf(4_055_000L + payout), credit.getToBalanceAfter());
        assertEquals(AuthMethod.SYSTEM, credit.getAuthMethod());

        Account settled = store.findAccount(SAVING);
        assertTrue(settled.isSettled());
        assertEquals(0L, settled.getBalance());
        assertEquals(50_000_000L, settled.getSavingPrincipal());

        List<Notification> notes = store.getNotifications(OWNER);
        assertEquals(1, notes.size());
        assertEquals(Notification.Type.SAVING_MATURED, notes.get(0).getType());
    }

    @Test
    public void maturedSaving_runningTwiceOrManyTimes_neverPaysTwice() {
        init(LocalDate.of(2026, 10, 20));
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        SettleMaturedSavingUseCase useCase = savingUseCase();

        assertEquals(1, useCase.settleMatured(OWNER).size());
        long balanceAfterFirst = store.findAccount(CHECKING).getBalance();
        assertTrue(useCase.settleMatured(OWNER).isEmpty());
        assertTrue(useCase.settleMatured(OWNER).isEmpty());
        assertEquals(balanceAfterFirst, store.findAccount(CHECKING).getBalance());
        assertEquals(1, store.getTransactions().size());
        assertEquals(1, store.getNotifications(OWNER).size());

        // Một lệnh tất toán trực tiếp sau khi đã tất toán cũng bị từ chối
        SettleMaturedSavingUseCase.EarlyResult again = useCase.settleEarly(OWNER, SAVING, policy, true);
        assertFalse(again.isSuccess());
        assertEquals(SettleMaturedSavingUseCase.Error.ALREADY_SETTLED, again.getError());
        assertEquals(balanceAfterFirst, store.findAccount(CHECKING).getBalance());
    }

    @Test
    public void notYetMaturedSaving_isLeftAlone() {
        init(LocalDate.of(2026, 10, 14));
        seedSaving(LocalDate.of(2026, 4, 15), 6); // đáo hạn 15/10
        assertTrue(savingUseCase().settleMatured(OWNER).isEmpty());
        assertEquals(4_055_000L, store.findAccount(CHECKING).getBalance());
        assertFalse(store.findAccount(SAVING).isSettled());
    }

    @Test
    public void maturedSaving_withoutPayoutAccountFallsBackToFirstChecking() {
        init(LocalDate.of(2026, 10, 15));
        store.saveAccount(Account.saving(SAVING, OWNER, "Tiết kiệm", 10_000_000L, 5.0, 6,
                LocalDate.of(2026, 10, 15))); // sổ mẫu: không ghi tài khoản nhận
        assertEquals(1, savingUseCase().settleMatured(OWNER).size());
        assertTrue(store.findAccount(CHECKING).getBalance() > 4_055_000L + 10_000_000L);
    }

    @Test
    public void earlySettlement_readsDemandRateFromTermZeroAndFollowsItsChanges() {
        init(LocalDate.of(2026, 7, 14)); // gửi từ 15/04: 90 ngày
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        SettleMaturedSavingUseCase useCase = savingUseCase();
        Account saving = store.findAccount(SAVING);

        assertEquals(61_644L, useCase.previewEarlyInterest(saving, policy)); // 0,5%
        assertTrue(rates.update(0, 1.0, "off-officer01", clock.instant()));
        // 50.000.000 x 1% x 90 / 365 = 123.287,67 -> 123.288
        assertEquals(123_288L, useCase.previewEarlyInterest(saving, policy));
        assertEquals(123_288L, useCase.settleEarly(OWNER, SAVING, policy, true).getSettlement().getInterest());
    }

    @Test
    public void demandRate_fallsBackToPolicyWhenTermZeroIsMissing() {
        Fakes.FakeRates empty = new Fakes.FakeRates();
        empty.rates.clear();
        assertEquals(policy.getDemandRatePercent(), DemandRate.resolve(empty, policy), 0.0);
        assertEquals(0.5, DemandRate.resolve(rates, 9.9), 0.0);
    }

    @Test
    public void earlySettlement_goesThroughCreditPipelineWithDemandRate_andIsIdempotent() {
        init(LocalDate.of(2026, 7, 14)); // gửi từ 15/04: 90 ngày
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        SettleMaturedSavingUseCase useCase = savingUseCase();

        assertEquals(61_644L, useCase.previewEarlyInterest(store.findAccount(SAVING), policy));
        SettleMaturedSavingUseCase.EarlyResult result = useCase.settleEarly(OWNER, SAVING, policy, true);
        assertTrue(result.isSuccess());
        assertEquals(61_644L, result.getSettlement().getInterest());
        assertEquals(4_055_000L + 50_061_644L, store.findAccount(CHECKING).getBalance());
        Transaction tx = result.getSettlement().getTransaction();
        assertEquals(Transaction.Type.INTEREST_CREDIT, tx.getType());
        assertEquals(AuthMethod.OTP, tx.getAuthMethod());
        assertNotNull(tx.getRefCode());
        assertTrue(store.findAccount(SAVING).isSettled());

        assertFalse(useCase.settleEarly(OWNER, SAVING, policy, true).isSuccess());
        assertEquals(4_055_000L + 50_061_644L, store.findAccount(CHECKING).getBalance());
    }

    @Test
    public void partialWithdrawal_creditsPrincipalPlusDemandInterest_keepsRestOpen_andIsIdempotent() {
        init(LocalDate.of(2026, 7, 14)); // gửi từ 15/04: 90 ngày, lãi không kỳ hạn 0,5%
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        SettleMaturedSavingUseCase useCase = savingUseCase();

        SettleMaturedSavingUseCase.EarlyResult result = useCase.withdrawPartial("wd-1", OWNER, SAVING, 20_000_000L,
                policy, true);
        assertTrue(result.isSuccess());
        // 20.000.000 x 0,5% x 90 / 365 = 24.657,5 -> 24.658
        assertEquals(24_658L, result.getSettlement().getInterest());
        assertEquals(4_055_000L + 20_024_658L, store.findAccount(CHECKING).getBalance());
        Account saving = store.findAccount(SAVING);
        assertEquals(30_000_000L, saving.getBalance());
        assertFalse(saving.isSettled());

        // Gửi lại cùng mã giao dịch: không trừ gốc hai lần
        assertTrue(useCase.withdrawPartial("wd-1", OWNER, SAVING, 20_000_000L, policy, true).isSuccess());
        assertEquals(30_000_000L, store.findAccount(SAVING).getBalance());
        assertEquals(4_055_000L + 20_024_658L, store.findAccount(CHECKING).getBalance());
    }

    @Test
    public void partialWithdrawal_rejectsBadAmountMissingOtpAndStrangers() {
        init(LocalDate.of(2026, 7, 14));
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        SettleMaturedSavingUseCase useCase = savingUseCase();

        assertEquals(SettleMaturedSavingUseCase.Error.OTP_REQUIRED,
                useCase.withdrawPartial("a", OWNER, SAVING, 1_000_000L, policy, false).getError());
        assertEquals(SettleMaturedSavingUseCase.Error.INVALID_AMOUNT,
                useCase.withdrawPartial("b", OWNER, SAVING, 0L, policy, true).getError());
        assertEquals(SettleMaturedSavingUseCase.Error.INVALID_AMOUNT,
                useCase.withdrawPartial("c", OWNER, SAVING, 50_000_000L, policy, true).getError());
        assertEquals(SettleMaturedSavingUseCase.Error.NOT_YOUR_ACCOUNT,
                useCase.withdrawPartial("d", "someone-else", SAVING, 1_000_000L, policy, true).getError());
        assertEquals(50_000_000L, store.findAccount(SAVING).getBalance());
        assertEquals(4_055_000L, store.findAccount(CHECKING).getBalance());
    }

    @Test
    public void partialWithdrawal_mustLeaveAtLeastMinimumPrincipal() {
        init(LocalDate.of(2026, 7, 14));
        seedSaving(LocalDate.of(2026, 4, 15), 6); // gốc 50.000.000
        SettleMaturedSavingUseCase useCase = savingUseCase();

        // Còn lại 500.000 (dưới 1.000.000): bị chặn, gốc giữ nguyên
        assertEquals(SettleMaturedSavingUseCase.Error.BELOW_MIN_REMAINING,
                useCase.withdrawPartial("m1", OWNER, SAVING, 49_500_000L, policy, true).getError());
        assertEquals(SettleMaturedSavingUseCase.Error.BELOW_MIN_REMAINING,
                useCase.withdrawPartial("m2", OWNER, SAVING, 49_999_999L, policy, true).getError());
        assertEquals(50_000_000L, store.findAccount(SAVING).getBalance());
        // Còn lại đúng 1.000.000: được
        assertTrue(useCase.withdrawPartial("m3", OWNER, SAVING, 49_000_000L, policy, true).isSuccess());
        assertEquals(1_000_000L, store.findAccount(SAVING).getBalance());
    }

    @Test
    public void earlySettlement_bigAmountNeedsOnlySmartOtp_notFace() {
        init(LocalDate.of(2026, 7, 14));
        seedSaving(LocalDate.of(2026, 4, 15), 6); // 50 triệu: vượt ngưỡng 10 triệu của BiometricRule
        SettleMaturedSavingUseCase useCase = savingUseCase();
        assertTrue(50_000_000L > policy.getBiometricPerTxn());

        // Không có OTP thì từ chối, không động đến tiền
        SettleMaturedSavingUseCase.EarlyResult noOtp = useCase.settleEarly(OWNER, SAVING, policy, false);
        assertEquals(SettleMaturedSavingUseCase.Error.OTP_REQUIRED, noOtp.getError());
        assertEquals(4_055_000L, store.findAccount(CHECKING).getBalance());
        assertFalse(store.findAccount(SAVING).isSettled());

        // Có OTP là đủ, không cần khuôn mặt dù trên 10 triệu
        SettleMaturedSavingUseCase.EarlyResult ok = useCase.settleEarly(OWNER, SAVING, policy, true);
        assertTrue(ok.isSuccess());
        assertEquals(AuthMethod.OTP, ok.getSettlement().getTransaction().getAuthMethod());
    }

    @Test
    public void earlySettlement_ofSomeoneElsesSaving_isRejected() {
        init(LocalDate.of(2026, 7, 14));
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        SettleMaturedSavingUseCase.EarlyResult result =
                savingUseCase().settleEarly("cus-other", SAVING, policy, true);
        assertEquals(SettleMaturedSavingUseCase.Error.NOT_YOUR_ACCOUNT, result.getError());
        assertEquals(4_055_000L, store.findAccount(CHECKING).getBalance());
    }

    // ---- Trả nợ ----

    /** Vay 850 triệu, 8,5%/năm, 20 năm, dư nợ giảm dần, trả tháng; kỳ 1 đến hạn {@code firstDue}. */
    private List<Installment> seedLoan(LocalDate firstDue) {
        LoanTerms terms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, firstDue.minusMonths(1));
        List<Installment> schedule = LoanSchedulers.generate(terms);
        Installment first = schedule.get(0);
        store.saveAccount(Account.mortgage(LOAN, OWNER, "Vay thế chấp", terms, CHECKING, first.getDueDate(),
                first.getTotal()));
        store.saveInstallments(LOAN, schedule);
        return schedule;
    }

    private LoanRepaymentUseCase.Request repay(String txnId, int no, boolean otp, boolean face) {
        return new LoanRepaymentUseCase.Request(txnId, OWNER, LOAN, no, otp, face, false);
    }

    @Test
    public void repayment_payFirstInstallment_updatesEverythingThroughStandardPipeline() {
        init(LocalDate.of(2026, 10, 20));
        List<Installment> schedule = seedLoan(LocalDate.of(2026, 11, 15));
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 20_000_000L));
        Installment first = schedule.get(0);
        Installment second = schedule.get(1);
        assertEquals(9_562_500L, first.getTotal()); // 850.000.000 / 240 + 850.000.000 x 8,5% / 12

        LoanRepaymentUseCase.Outcome outcome = loanUseCase().execute(repay("t1", 1, true, false), policy);
        assertTrue(outcome.isSuccess());
        Transaction tx = outcome.getTransaction();
        assertEquals(Transaction.Type.LOAN_REPAYMENT, tx.getType());
        assertEquals(Transaction.Direction.OUT, tx.getDirection());
        assertEquals(first.getTotal(), tx.getAmount());
        assertEquals(AuthMethod.OTP, tx.getAuthMethod());
        assertNotNull(tx.getRefCode());

        assertEquals(20_000_000L - first.getTotal(), store.findAccount(CHECKING).getBalance());
        List<Installment> after = store.findInstallments(LOAN);
        assertEquals(InstallmentStatus.PAID, after.get(0).getStatus());
        assertEquals(InstallmentStatus.PENDING, after.get(1).getStatus());
        Account loan = store.findAccount(LOAN);
        assertEquals(first.getBalanceAfter(), loan.getBalance()); // dư nợ giảm đúng phần gốc kỳ 1
        assertEquals(850_000_000L - first.getPrincipalPart(), loan.getBalance());
        assertEquals(second.getDueDate(), loan.getNextDueDate());
        assertEquals(Long.valueOf(second.getTotal()), loan.getNextDueAmount());
        assertEquals(LoanStatus.CURRENT, loan.getLoanStatus());
        assertEquals(1, LoanRepaymentUseCase.paidCount(after));
    }

    @Test
    public void repayment_onlyTheEarliestUnpaidInstallmentCanBePaid() {
        init(LocalDate.of(2026, 10, 20));
        seedLoan(LocalDate.of(2026, 11, 15));
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 50_000_000L));

        LoanRepaymentUseCase.Outcome skip = loanUseCase().execute(repay("t1", 2, true, false), policy);
        assertFalse(skip.isSuccess());
        assertEquals(TransferFailure.INSTALLMENT_NOT_PAYABLE, skip.getFailure());
        assertEquals(50_000_000L, store.findAccount(CHECKING).getBalance());
        assertEquals(InstallmentStatus.PENDING, store.findInstallments(LOAN).get(0).getStatus());
    }

    @Test
    public void repayment_sameTxnId_neverChargesTwice() {
        init(LocalDate.of(2026, 10, 20));
        seedLoan(LocalDate.of(2026, 11, 15));
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 50_000_000L));
        LoanRepaymentUseCase useCase = loanUseCase();

        LoanRepaymentUseCase.Outcome first = useCase.execute(repay("t1", 1, true, false), policy);
        long balance = store.findAccount(CHECKING).getBalance();
        LoanRepaymentUseCase.Outcome again = useCase.execute(repay("t1", 1, true, false), policy);
        assertTrue(first.isSuccess());
        assertTrue(again.isSuccess());
        assertEquals(balance, store.findAccount(CHECKING).getBalance());
        assertEquals(1, LoanRepaymentUseCase.paidCount(store.findInstallments(LOAN)));
    }

    @Test
    public void repayment_withoutOtp_neverMovesMoney() {
        init(LocalDate.of(2026, 10, 20));
        seedLoan(LocalDate.of(2026, 11, 15));
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 50_000_000L));

        LoanRepaymentUseCase.Outcome outcome = loanUseCase().execute(repay("t1", 1, false, false), policy);
        assertFalse(outcome.isSuccess());
        assertEquals(TransferFailure.OTP_REQUIRED, outcome.getFailure());
        assertEquals(50_000_000L, store.findAccount(CHECKING).getBalance());
        assertEquals(0, LoanRepaymentUseCase.paidCount(store.findInstallments(LOAN)));
        assertEquals(850_000_000L, store.findAccount(LOAN).getBalance());
    }

    @Test
    public void repayment_overBiometricThresholdNeedsFace() {
        init(LocalDate.of(2026, 10, 20));
        seedLoan(LocalDate.of(2026, 11, 15)); // kỳ 1 = 9.562.500, dưới 10 triệu
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 50_000_000L));
        // Đổi sang thiết bị mới thì BiometricRule yêu cầu khuôn mặt dù số tiền nhỏ
        LoanRepaymentUseCase.Request newDevice =
                new LoanRepaymentUseCase.Request("t1", OWNER, LOAN, 1, true, false, true);
        LoanRepaymentUseCase.Outcome denied = loanUseCase().execute(newDevice, policy);
        assertEquals(TransferFailure.FACE_REQUIRED, denied.getFailure());
        assertEquals(50_000_000L, store.findAccount(CHECKING).getBalance());

        LoanRepaymentUseCase.Request withFace =
                new LoanRepaymentUseCase.Request("t2", OWNER, LOAN, 1, true, true, true);
        LoanRepaymentUseCase.Outcome ok = loanUseCase().execute(withFace, policy);
        assertTrue(ok.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, ok.getTransaction().getAuthMethod());
    }

    @Test
    public void repayment_insufficientBalance_failsAndKeepsScheduleUntouched() {
        init(LocalDate.of(2026, 10, 20));
        seedLoan(LocalDate.of(2026, 11, 15)); // số dư 4.055.000 < 9.562.500
        LoanRepaymentUseCase.Outcome outcome = loanUseCase().execute(repay("t1", 1, true, false), policy);
        assertFalse(outcome.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, outcome.getFailure());
        assertEquals(4_055_000L, store.findAccount(CHECKING).getBalance());
        assertEquals(InstallmentStatus.PENDING, store.findInstallments(LOAN).get(0).getStatus());
        assertEquals(850_000_000L, store.findAccount(LOAN).getBalance());
    }

    @Test
    public void repayment_ofSomeoneElsesLoan_isRejected() {
        init(LocalDate.of(2026, 10, 20));
        seedLoan(LocalDate.of(2026, 11, 15));
        LoanRepaymentUseCase.Request stranger =
                new LoanRepaymentUseCase.Request("t1", "cus-other", LOAN, 1, true, false, false);
        assertEquals(TransferFailure.LOAN_NOT_FOUND, loanUseCase().execute(stranger, policy).getFailure());
    }

    @Test
    public void repayment_lastInstallmentPaysOffTheLoan() {
        init(LocalDate.of(2026, 10, 20));
        LoanTerms terms = new LoanTerms(1_000_000L, 12.0, 1, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, LocalDate.of(2026, 10, 15));
        List<Installment> schedule = LoanSchedulers.generate(terms);
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 50_000_000L));
        store.saveAccount(Account.mortgage(LOAN, OWNER, "Vay nhỏ", terms, CHECKING, schedule.get(0).getDueDate(),
                schedule.get(0).getTotal()));
        store.saveInstallments(LOAN, schedule);
        LoanRepaymentUseCase useCase = loanUseCase();
        for (int no = 1; no <= schedule.size(); no++) {
            assertTrue(useCase.execute(repay("pay-" + no, no, true, false), policy).isSuccess());
        }
        Account loan = store.findAccount(LOAN);
        assertEquals(LoanStatus.PAID_OFF, loan.getLoanStatus());
        assertEquals(0L, loan.getBalance());
        assertNull(loan.getNextDueDate());
        assertNull(LoanRepaymentUseCase.nextUnpaid(store.findInstallments(LOAN)));
    }

    // ---- Quá hạn và nhắc nợ khi mở app ----

    @Test
    public void refresh_marksPastDueInstallmentsOverdue_andCreatesNotificationsOnce() {
        init(LocalDate.of(2026, 12, 20)); // kỳ 1 (15/11) và kỳ 2 (15/12) đã qua
        seedLoan(LocalDate.of(2026, 11, 15));
        LoanRepaymentUseCase useCase = loanUseCase();

        assertEquals(2, useCase.refreshStatuses(OWNER));
        List<Installment> schedule = store.findInstallments(LOAN);
        assertEquals(InstallmentStatus.OVERDUE, schedule.get(0).getStatus());
        assertEquals(InstallmentStatus.OVERDUE, schedule.get(1).getStatus());
        assertEquals(InstallmentStatus.PENDING, schedule.get(2).getStatus());
        assertEquals(LoanStatus.OVERDUE, store.findAccount(LOAN).getLoanStatus());
        int overdue = 0;
        for (Notification n : store.getNotifications(OWNER)) {
            if (n.getType() == Notification.Type.LOAN_OVERDUE) {
                overdue++;
            }
        }
        assertEquals(2, overdue);

        // Mở app lần nữa: không tạo trùng
        assertEquals(0, useCase.refreshStatuses(OWNER));
        assertEquals(2, store.getNotifications(OWNER).size());
        // Không tự trừ tiền
        assertEquals(4_055_000L, store.findAccount(CHECKING).getBalance());
    }

    @Test
    public void refresh_dueWithinThreeDays_createsOneDueSoonReminder() {
        init(LocalDate.of(2026, 11, 12)); // kỳ 1 đến hạn 15/11: còn 3 ngày
        seedLoan(LocalDate.of(2026, 11, 15));
        LoanRepaymentUseCase useCase = loanUseCase();
        assertEquals(1, useCase.refreshStatuses(OWNER));
        assertEquals(Notification.Type.LOAN_DUE_SOON, store.getNotifications(OWNER).get(0).getType());
        assertEquals(InstallmentStatus.PENDING, store.findInstallments(LOAN).get(0).getStatus());
        assertEquals(0, useCase.refreshStatuses(OWNER));
    }

    @Test
    public void refresh_farFromDue_createsNothing_andDueDayItselfIsNotOverdue() {
        init(LocalDate.of(2026, 11, 1));
        seedLoan(LocalDate.of(2026, 11, 15));
        assertEquals(0, loanUseCase().refreshStatuses(OWNER));
        assertTrue(store.getNotifications(OWNER).isEmpty());

        init(LocalDate.of(2026, 11, 15)); // đúng ngày đến hạn: chưa quá hạn
        seedLoan(LocalDate.of(2026, 11, 15));
        loanUseCase().refreshStatuses(OWNER);
        assertEquals(InstallmentStatus.PENDING, store.findInstallments(LOAN).get(0).getStatus());
        assertEquals(LoanStatus.CURRENT, store.findAccount(LOAN).getLoanStatus());
    }

    @Test
    public void payingAnOverdueInstallment_clearsOverdueWhenNoneLeft() {
        init(LocalDate.of(2026, 11, 20)); // chỉ kỳ 1 quá hạn
        seedLoan(LocalDate.of(2026, 11, 15));
        store.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán chính", 50_000_000L));
        LoanRepaymentUseCase useCase = loanUseCase();
        useCase.refreshStatuses(OWNER);
        assertEquals(LoanStatus.OVERDUE, store.findAccount(LOAN).getLoanStatus());

        assertTrue(useCase.execute(repay("t1", 1, true, false), policy).isSuccess());
        assertEquals(LoanStatus.CURRENT, store.findAccount(LOAN).getLoanStatus());
        assertEquals(InstallmentStatus.PAID, store.findInstallments(LOAN).get(0).getStatus());
    }

    @Test
    public void refreshProducts_runsBothAndIsIdempotent() {
        init(LocalDate.of(2026, 12, 20));
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        seedLoan(LocalDate.of(2026, 11, 15));
        RefreshProductsUseCase refresh = new RefreshProductsUseCase(savingUseCase(), loanUseCase());
        refresh.run(OWNER);
        long balance = store.findAccount(CHECKING).getBalance();
        int notes = store.getNotifications(OWNER).size();
        refresh.run(OWNER);
        assertEquals(balance, store.findAccount(CHECKING).getBalance());
        assertEquals(notes, store.getNotifications(OWNER).size());
        assertTrue(store.findAccount(SAVING).isSettled());
        assertEquals(new ArrayList<>(store.getTransactions()).size(), 1);
        assertEquals(Instant.parse("2026-12-20T02:00:00Z"), clock.instant());
    }
}
