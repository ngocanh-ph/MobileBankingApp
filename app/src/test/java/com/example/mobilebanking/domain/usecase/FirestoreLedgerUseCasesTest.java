package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.data.firebase.DocRunner;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.firebase.FirestoreTransferLedger;
import com.example.mobilebanking.data.firebase.InMemoryDocRunner;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.SavingTerms;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;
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
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.loan.LoanSchedulers;
import com.example.mobilebanking.domain.service.transaction.TransactionService;
import com.example.mobilebanking.domain.usecase.account.SettleMaturedSavingUseCase;
import com.example.mobilebanking.domain.usecase.account.UpdateLimitsUseCase;
import com.example.mobilebanking.domain.usecase.loan.LoanRepaymentUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Các use case tiết kiệm, khoản vay, hạn mức chạy trên sổ cái Firestore (Firestore giả): đáo hạn và tất toán đi qua
 * pipeline INTEREST_CREDIT, trả nợ đi qua pipeline thanh toán, và mọi thay đổi tiền đều kèm {@code lastTxnId} và
 * {@code relatedAccount} để Security Rules đối chiếu.
 */
public class FirestoreLedgerUseCasesTest {

    private static final String OWNER = "cus-1";
    private static final String CHECKING = "3344345334";
    private static final String SAVING = "5566001122";
    private static final String LOAN = "9900112233";
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant OPENED = Instant.parse("2026-01-01T00:00:00Z");
    private final Policy policy = Policy.simulatedDefault();
    private final Fakes.FakeRates rates = new Fakes.FakeRates();

    private InMemoryDocRunner runner;
    private FirestoreTransferLedger ledger;
    private DocAccounts accounts;
    private TransactionService service;
    private Clock clock;

    /** AccountRepository đọc từ cùng Firestore giả (chỉ các hàm đồng bộ mà use case cần). */
    private static final class DocAccounts implements AccountRepository {
        private final InMemoryDocRunner runner;

        DocAccounts(InMemoryDocRunner runner) {
            this.runner = runner;
        }

        @NonNull
        @Override
        public LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid) {
            return null;
        }

        @NonNull
        @Override
        public LiveData<Resource<Account>> getAccount(@NonNull String accountNumber) {
            return null;
        }

        @NonNull
        @Override
        public LiveData<List<Account>> accountsLive() {
            return null;
        }

        @Nullable
        @Override
        public Account findAccountNow(@NonNull String accountNumber) {
            Map<String, Object> doc = runner.read("accounts/" + accountNumber);
            return doc == null ? null : FirestoreMappers.account(accountNumber, doc);
        }

        @NonNull
        @Override
        public List<Account> findAccountsByOwner(@NonNull String ownerUid) {
            List<Account> result = new ArrayList<>();
            for (Account account : getAllAccountsNow()) {
                if (account.getOwnerUid().equals(ownerUid)) {
                    result.add(account);
                }
            }
            return result;
        }

        @NonNull
        @Override
        public List<Account> getAllAccountsNow() {
            List<Account> result = new ArrayList<>();
            for (DocRunner.Entry entry : runner.list("accounts")) {
                Account account = FirestoreMappers.account(entry.id, entry.data);
                if (account != null) {
                    result.add(account);
                }
            }
            return result;
        }

        @Override
        public boolean createAccount(@NonNull Account account) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> installments) {
            throw new UnsupportedOperationException();
        }

        @NonNull
        @Override
        public LiveData<Resource<List<Installment>>> getInstallments(@NonNull String accountNumber) {
            return null;
        }
    }

    private static Clock clockAt(LocalDate day) {
        return Clock.fixed(day.atTime(9, 0).atZone(VN).toInstant(), VN);
    }

    private void init(LocalDate today, long checkingBalance) {
        clock = clockAt(today);
        runner = new InMemoryDocRunner();
        User actor = new User(OWNER, "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER, "0012345");
        ledger = new FirestoreTransferLedger(runner, clock, () -> actor, () -> "device-1");
        accounts = new DocAccounts(runner);
        service = new TransactionService(ledger, clock, new TransferLimitRule(policy));
        put(Account.checking(CHECKING, OWNER, "Thanh toán chính", checkingBalance));
    }

    private void put(Account account) {
        runner.put("accounts/" + account.getNumber(), FirestoreMappers.accountDoc(account, OPENED));
    }

    private Account account(String number) {
        return FirestoreMappers.account(number, runner.doc("accounts/" + number));
    }

    private SettleMaturedSavingUseCase savingUseCase() {
        return new SettleMaturedSavingUseCase(ledger, accounts, service, rates, clock);
    }

    private LoanRepaymentUseCase loanUseCase() {
        return new LoanRepaymentUseCase(ledger, accounts, service, clock);
    }

    private void seedSaving(LocalDate start, int months) {
        put(Account.saving(SAVING, OWNER, "Tiết kiệm 6 tháng", 50_000_000L, 5.2, months, start.plusMonths(months),
                new SavingTerms(start, CHECKING, 50_000_000L, false)));
    }

    private List<Installment> seedLoan(LocalDate firstDue) {
        LoanTerms terms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, firstDue.minusMonths(1));
        List<Installment> schedule = LoanSchedulers.generate(terms);
        Installment first = schedule.get(0);
        put(Account.mortgage(LOAN, OWNER, "Vay thế chấp", terms, CHECKING, first.getDueDate(), first.getTotal()));
        for (Installment installment : schedule) {
            runner.put("accounts/" + LOAN + "/installments/" + installment.getNo(),
                    FirestoreMappers.installmentDoc(installment));
        }
        return schedule;
    }

    // ---- Tiết kiệm ----

    @Test
    public void maturedSaving_creditsCheckingOnceAndLinksSavingToTheSameTransaction() {
        init(LocalDate.of(2026, 10, 15), 4_055_000L);
        seedSaving(LocalDate.of(2026, 4, 15), 6);

        List<SettleMaturedSavingUseCase.Settlement> first = savingUseCase().settleMatured(OWNER);

        assertEquals(1, first.size());
        long payout = 50_000_000L + 1_303_562L;
        assertEquals(4_055_000L + payout, account(CHECKING).getBalance());
        Account settled = account(SAVING);
        assertTrue(settled.isSettled());
        assertEquals(0L, settled.getBalance());
        assertEquals(AccountStatus.CLOSED, settled.getStatus());

        String txnId = SettleMaturedSavingUseCase.txnIdFor(SAVING);
        Map<String, Object> doc = runner.doc("transactions/" + txnId);
        assertEquals("INTEREST_CREDIT", doc.get("type"));
        assertNull(doc.get("fromAccount"));
        assertEquals(CHECKING, doc.get("toAccount"));
        assertEquals(payout, doc.get("amount"));
        assertEquals(SAVING, doc.get("relatedAccount"));
        assertEquals("SYSTEM", doc.get("authMethod"));
        assertEquals(txnId, runner.doc("accounts/" + CHECKING).get("lastTxnId"));
        assertEquals(txnId, runner.doc("accounts/" + SAVING).get("lastTxnId"));
        assertEquals("TRANSACTION", runner.doc("auditLogs/txn-" + txnId).get("action"));

        long balanceAfterFirst = account(CHECKING).getBalance();
        assertTrue(savingUseCase().settleMatured(OWNER).isEmpty());
        assertEquals(balanceAfterFirst, account(CHECKING).getBalance());
        assertEquals(1, runner.count("transactions/"));
    }

    @Test
    public void earlySettlement_usesDemandRateFromFirestoreRatesAndNeedsOnlyOtp() {
        init(LocalDate.of(2026, 7, 14), 4_055_000L);
        seedSaving(LocalDate.of(2026, 4, 15), 6);
        SettleMaturedSavingUseCase useCase = savingUseCase();

        assertEquals(SettleMaturedSavingUseCase.Error.OTP_REQUIRED,
                useCase.settleEarly(OWNER, SAVING, policy, false).getError());
        assertEquals(4_055_000L, account(CHECKING).getBalance());

        SettleMaturedSavingUseCase.EarlyResult ok = useCase.settleEarly(OWNER, SAVING, policy, true);
        assertTrue(ok.isSuccess());
        assertEquals(61_644L, ok.getSettlement().getInterest());
        assertEquals(4_055_000L + 50_061_644L, account(CHECKING).getBalance());
        assertEquals("OTP", runner.doc("transactions/" + SettleMaturedSavingUseCase.txnIdFor(SAVING))
                .get("authMethod"));
        assertEquals(SettleMaturedSavingUseCase.Error.ALREADY_SETTLED,
                useCase.settleEarly(OWNER, SAVING, policy, true).getError());
    }

    // ---- Khoản vay ----

    @Test
    public void repayment_debitsCheckingAndUpdatesLoanAndInstallmentInOneTransaction() {
        init(LocalDate.of(2026, 10, 20), 20_000_000L);
        List<Installment> schedule = seedLoan(LocalDate.of(2026, 11, 15));
        Installment first = schedule.get(0);
        Installment second = schedule.get(1);

        LoanRepaymentUseCase.Outcome outcome = loanUseCase().execute(
                new LoanRepaymentUseCase.Request("r1", OWNER, LOAN, 1, true, false, false), policy);

        assertTrue(outcome.isSuccess());
        assertEquals(20_000_000L - first.getTotal(), account(CHECKING).getBalance());
        Account loan = account(LOAN);
        assertEquals(850_000_000L - first.getPrincipalPart(), loan.getBalance());
        assertEquals(second.getDueDate(), loan.getNextDueDate());
        assertEquals(LoanStatus.CURRENT, loan.getLoanStatus());

        Map<String, Object> doc = runner.doc("transactions/r1");
        assertEquals("LOAN_REPAYMENT", doc.get("type"));
        assertEquals(CHECKING, doc.get("fromAccount"));
        assertNull(doc.get("toAccount"));
        assertEquals(first.getTotal(), doc.get("amount"));
        assertEquals(LOAN, doc.get("relatedAccount"));
        assertEquals("r1", runner.doc("accounts/" + CHECKING).get("lastTxnId"));
        assertEquals("r1", runner.doc("accounts/" + LOAN).get("lastTxnId"));
        Map<String, Object> installment = runner.doc("accounts/" + LOAN + "/installments/1");
        assertEquals("PAID", installment.get("status"));
        assertEquals("r1", installment.get("paidTxnId"));
        assertEquals("PENDING", runner.doc("accounts/" + LOAN + "/installments/2").get("status"));
    }

    @Test
    public void repayment_sameTxnIdOrSkippedInstallment_neverChargesTwice() {
        init(LocalDate.of(2026, 10, 20), 50_000_000L);
        seedLoan(LocalDate.of(2026, 11, 15));
        LoanRepaymentUseCase useCase = loanUseCase();

        LoanRepaymentUseCase.Outcome skip = useCase.execute(
                new LoanRepaymentUseCase.Request("r0", OWNER, LOAN, 2, true, false, false), policy);
        assertEquals(TransferFailure.INSTALLMENT_NOT_PAYABLE, skip.getFailure());
        assertEquals(50_000_000L, account(CHECKING).getBalance());

        assertTrue(useCase.execute(new LoanRepaymentUseCase.Request("r1", OWNER, LOAN, 1, true, false, false),
                policy).isSuccess());
        long balance = account(CHECKING).getBalance();
        assertTrue(useCase.execute(new LoanRepaymentUseCase.Request("r1", OWNER, LOAN, 1, true, false, false),
                policy).isSuccess());
        assertEquals(balance, account(CHECKING).getBalance());
        assertEquals(1, LoanRepaymentUseCase.paidCount(ledger.findInstallments(LOAN)));
    }

    @Test
    public void twoDevicesPayingTheSameInstallmentChargeOnlyOnce() {
        init(LocalDate.of(2026, 10, 20), 50_000_000L);
        seedLoan(LocalDate.of(2026, 11, 15));
        LoanRepaymentUseCase useCase = loanUseCase();
        boolean[] otherDevicePaid = new boolean[1];
        runner.beforeCommit = () -> otherDevicePaid[0] = useCase.execute(
                new LoanRepaymentUseCase.Request("rB", OWNER, LOAN, 1, true, false, false), policy).isSuccess();

        LoanRepaymentUseCase.Outcome deviceA = useCase.execute(
                new LoanRepaymentUseCase.Request("rA", OWNER, LOAN, 1, true, false, false), policy);

        assertTrue(otherDevicePaid[0]);
        assertFalse(deviceA.isSuccess());
        assertEquals(TransferFailure.INSTALLMENT_NOT_PAYABLE, deviceA.getFailure());
        assertEquals(1, LoanRepaymentUseCase.paidCount(ledger.findInstallments(LOAN)));
        assertEquals(50_000_000L - 9_562_500L, account(CHECKING).getBalance());
        assertFalse(runner.exists("transactions/rA") && "SUCCESS".equals(runner.doc("transactions/rA").get("status")));
    }

    @Test
    public void overdueRefresh_marksInstallmentWithoutMoneyFieldsAndNotifiesOnce() {
        init(LocalDate.of(2026, 11, 20), 1_000_000L);
        seedLoan(LocalDate.of(2026, 11, 15)); // kỳ 1 đã quá hạn

        assertEquals(1, loanUseCase().refreshStatuses(OWNER));
        assertEquals(0, loanUseCase().refreshStatuses(OWNER));

        assertEquals("OVERDUE", runner.doc("accounts/" + LOAN + "/installments/1").get("status"));
        assertNull(runner.doc("accounts/" + LOAN + "/installments/1").get("paidTxnId"));
        Account loan = account(LOAN);
        assertEquals(LoanStatus.OVERDUE, loan.getLoanStatus());
        assertEquals(850_000_000L, loan.getBalance());
        assertNull(runner.doc("accounts/" + LOAN).get("lastTxnId")); // không động tới tiền nên không cần giao dịch
        assertEquals(0, runner.count("transactions/"));
        assertEquals(1, runner.count("users/" + OWNER + "/notifications/"));
        Notification overdue = FirestoreMappers.notification("ntf-loan-" + LOAN + "-1-overdue",
                runner.doc("users/" + OWNER + "/notifications/ntf-loan-" + LOAN + "-1-overdue"));
        assertNotNull(overdue);
        assertEquals(Notification.Type.LOAN_OVERDUE, overdue.getType());
    }

    // ---- Hạn mức ----

    @Test
    public void updatingLimits_writesOnlyTheLimitFields() {
        init(LocalDate.of(2026, 10, 20), 5_000_000L);
        UpdateLimitsUseCase useCase = new UpdateLimitsUseCase(ledger, new Fakes.FakeAudit(), clock);
        UpdateLimitsUseCase.Result result = useCase.execute(OWNER, CHECKING, 2_000_000L, 10_000_000L, policy, true);

        assertTrue(result.isSuccess());
        assertEquals(2_000_000L, account(CHECKING).getPerTxnLimit());
        assertEquals(10_000_000L, account(CHECKING).getDailyLimit());
        assertEquals(5_000_000L, account(CHECKING).getBalance());
        assertNull(runner.doc("accounts/" + CHECKING).get("lastTxnId"));
        assertEquals(1, runner.lastCommittedPaths.size());
    }

    @Test
    public void rateChangeNotificationsAreWrittenOutsideAnyMoneyTransaction() {
        init(LocalDate.of(2026, 10, 20), 5_000_000L);
        ledger.addNotification(OWNER, new Notification("ntf-rate-1", Notification.Type.RATE_CHANGED, "Lãi suất",
                "Thay đổi", clock.instant(), false, null));
        assertTrue(runner.exists("users/" + OWNER + "/notifications/ntf-rate-1"));
        assertTrue(ledger.hasNotification(OWNER, "ntf-rate-1"));
        assertFalse(ledger.hasNotification(OWNER, "ntf-rate-2"));
        assertEquals(AuthMethod.OTP, AuthMethod.valueOf("OTP"));
    }
}
