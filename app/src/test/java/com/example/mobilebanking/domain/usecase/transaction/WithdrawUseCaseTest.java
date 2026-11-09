package com.example.mobilebanking.domain.usecase.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.data.InMemoryTransferLedger;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.PaymentResult;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Khối 13B: khách tự rút tiền mặt (số dư, hạn mức, quét mặt, loại tài khoản, idempotent, OTP, thông báo). */
public class WithdrawUseCaseTest {

    private static final class TestLedger extends InMemoryTransferLedger {
        void addAccount(Account account) {
            seedAccount(account);
        }
    }

    private static final String UID = "u1";
    private static final String OTHER_UID = "u2";
    private static final String CHECKING = "3344345334";
    private static final String SMALL = "7788120944";
    private static final String LOCKED = "7788120955";
    private static final String SAVING = "5566001122";
    private static final String OTHERS = "1122334455";
    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z"); // 10:00 ngày 14/10/2026 giờ VN
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 14);

    private final Policy policy = Policy.simulatedDefault();
    private TestLedger ledger;
    private WithdrawUseCase useCase;

    @Before
    public void setUp() {
        ledger = new TestLedger();
        ledger.addAccount(Account.checking(CHECKING, UID, "Thanh toán chính", 55_255_000L));
        // Hạn mức riêng của khách: 10 triệu mỗi giao dịch và mỗi ngày
        ledger.addAccount(Account.checking(SMALL, UID, "Thanh toán phụ", 50_000_000L, AccountStatus.ACTIVE,
                10_000_000L, 10_000_000L, 0L, null));
        ledger.addAccount(Account.checking(LOCKED, UID, "Thanh toán bị khóa", 5_000_000L, AccountStatus.FROZEN,
                50_000_000L, 100_000_000L, 0L, null));
        ledger.addAccount(Account.saving(SAVING, UID, "Tiết kiệm 6 tháng", 30_000_000L, 5.2, 6,
                TODAY.plusMonths(3)));
        ledger.addAccount(Account.checking(OTHERS, OTHER_UID, "Thanh toán của người khác", 8_000_000L));
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        TransactionService service = new TransactionService(ledger, clock, new TransferLimitRule(policy));
        useCase = new WithdrawUseCase(ledger, service, clock);
    }

    private static WithdrawUseCase.Request request(String txnId, String account, long amount, boolean otp,
                                                   boolean face) {
        return new WithdrawUseCase.Request(txnId, UID, account, amount, "Rút tiền chi tiêu", otp, face, false);
    }

    private long balance(String number) {
        return ledger.findAccount(number).getBalance();
    }

    private Transaction row(String txnId) {
        Transaction found = ledger.findTransaction(txnId + "-out");
        assertNotNull("Không có giao dịch " + txnId, found);
        return found;
    }

    private int rowCount(String txnId) {
        int count = 0;
        for (Transaction t : ledger.getTransactions()) {
            if (txnId.equals(t.getTxnId())) {
                count++;
            }
        }
        return count;
    }

    // ---- thành công ----

    @Test
    public void withdraw500k_debitsBalance_writesWithdrawRow_notifies_andCountsTowardDailyLimit() {
        PaymentResult<Void> result = useCase.execute(request("w1", CHECKING, 500_000L, true, false), policy);

        assertTrue(result.isSuccess());
        assertEquals(54_755_000L, balance(CHECKING));
        Transaction t = row("w1");
        assertEquals(Transaction.Type.WITHDRAW, t.getType());
        assertEquals(Transaction.Direction.OUT, t.getDirection());
        assertEquals(Transaction.Status.SUCCESS, t.getStatus());
        assertEquals(500_000L, t.getAmount());
        assertEquals(0L, t.getFee());
        assertEquals(AuthMethod.OTP, t.getAuthMethod());
        assertEquals(Long.valueOf(54_755_000L), t.getFromBalanceAfter());
        assertNotNull(t.getRefCode());
        assertEquals("Rút tiền mặt · Rút tiền chi tiêu", t.getDescription());
        assertEquals(500_000L, ledger.findAccount(CHECKING).getEffectiveDailyUsed(TODAY));

        List<Notification> notes = ledger.getNotifications(UID);
        assertEquals(1, notes.size());
        assertEquals(Notification.Type.PAYMENT_SENT, notes.get(0).getType());
        assertEquals("Rút tiền thành công", notes.get(0).getTitle());
    }

    @Test
    public void emptyNote_usesDefaultDescription() {
        useCase.execute(new WithdrawUseCase.Request("w0", UID, CHECKING, 500_000L, "   ", true, false, false), policy);

        assertEquals(WithdrawUseCase.DEFAULT_DESCRIPTION, row("w0").getDescription());
    }

    // ---- quét mặt giống chuyển tiền ----

    @Test
    public void withdraw12m_withFace_succeedsWithOtpFace() {
        PaymentResult<Void> result = useCase.execute(request("w2", CHECKING, 12_000_000L, true, true), policy);

        assertTrue(result.isSuccess());
        assertEquals(43_255_000L, balance(CHECKING));
        assertEquals(AuthMethod.OTP_FACE, row("w2").getAuthMethod());
    }

    @Test
    public void withdraw12m_withoutFace_isRejectedAndMoneyUntouched() {
        PaymentResult<Void> result = useCase.execute(request("w3", CHECKING, 12_000_000L, true, false), policy);

        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.FACE_REQUIRED, result.getFailure());
        assertEquals(55_255_000L, balance(CHECKING));
        assertEquals(Transaction.Status.FAILED, row("w3").getStatus());
    }

    @Test
    public void exactlyAtPerTxnThreshold_needsOnlyOtp_butDailyTotalOverThresholdNeedsFace() {
        assertTrue(useCase.execute(request("a1", CHECKING, 10_000_000L, true, false), policy).isSuccess());
        assertTrue(useCase.execute(request("a2", CHECKING, 9_000_000L, true, false), policy).isSuccess());
        // đã rút 19 triệu hôm nay: thêm 2 triệu vượt 20 triệu/ngày nên cần quét mặt dù số tiền nhỏ
        PaymentResult<Void> noFace = useCase.execute(request("a3", CHECKING, 2_000_000L, true, false), policy);
        assertEquals(TransferFailure.FACE_REQUIRED, noFace.getFailure());
        assertTrue(useCase.execute(request("a4", CHECKING, 2_000_000L, true, true), policy).isSuccess());
    }

    @Test
    public void newDevice_needsFaceEvenForSmallAmount() {
        WithdrawUseCase.Request request =
                new WithdrawUseCase.Request("nd", UID, CHECKING, 500_000L, "", true, false, true);

        assertEquals(TransferFailure.FACE_REQUIRED, useCase.execute(request, policy).getFailure());
    }

    // ---- lỗi nghiệp vụ: tiền không bị trừ, để lại dấu vết FAILED ----

    @Test
    public void insufficientBalance_isRejectedWithFailedRow() {
        PaymentResult<Void> result = useCase.execute(request("w4", CHECKING, 60_000_000L, true, true), policy);

        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, result.getFailure());
        assertEquals(55_255_000L, balance(CHECKING));
        Transaction failed = row("w4");
        assertEquals(Transaction.Status.FAILED, failed.getStatus());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, failed.getFailure());
        assertNull(failed.getFromBalanceAfter());
        assertTrue(ledger.getNotifications(UID).isEmpty());
    }

    @Test
    public void exceedsPerTxnLimit_isRejected() {
        PaymentResult<Void> result = useCase.execute(request("w5", SMALL, 12_000_000L, true, true), policy);

        assertEquals(TransferFailure.EXCEEDS_PER_TXN_LIMIT, result.getFailure());
        assertEquals(50_000_000L, balance(SMALL));
    }

    @Test
    public void exceedsDailyLimit_afterEarlierWithdrawalsToday() {
        assertTrue(useCase.execute(request("d1", SMALL, 6_000_000L, true, false), policy).isSuccess());

        PaymentResult<Void> second = useCase.execute(request("d2", SMALL, 6_000_000L, true, false), policy);

        assertEquals(TransferFailure.EXCEEDS_DAILY_LIMIT, second.getFailure());
        assertEquals(44_000_000L, balance(SMALL));
        assertEquals(6_000_000L, ledger.findAccount(SMALL).getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void lockedAccount_isRejected() {
        PaymentResult<Void> result = useCase.execute(request("w6", LOCKED, 500_000L, true, false), policy);

        assertEquals(TransferFailure.ACCOUNT_NOT_ACTIVE, result.getFailure());
        assertEquals(5_000_000L, balance(LOCKED));
    }

    @Test
    public void savingAccount_cannotBeWithdrawn() {
        PaymentResult<Void> result = useCase.execute(request("w7", SAVING, 500_000L, true, false), policy);

        assertEquals(TransferFailure.ACCOUNT_NOT_WITHDRAWABLE, result.getFailure());
        assertEquals(30_000_000L, balance(SAVING));
        assertEquals(Transaction.Status.FAILED, row("w7").getStatus());
    }

    @Test
    public void someoneElsesAccount_isRejectedWithoutTrace() {
        PaymentResult<Void> result = useCase.execute(request("w8", OTHERS, 500_000L, true, false), policy);

        assertEquals(TransferFailure.ACCOUNT_NOT_FOUND, result.getFailure());
        assertEquals(8_000_000L, balance(OTHERS));
        assertEquals(0, rowCount("w8"));
    }

    @Test
    public void nonPositiveAmount_isRejected() {
        assertEquals(TransferFailure.AMOUNT_INVALID,
                useCase.execute(request("z0", CHECKING, 0, true, false), policy).getFailure());
        assertEquals(55_255_000L, balance(CHECKING));
    }

    // ---- xác thực ----

    @Test
    public void withoutOtp_isRejected() {
        PaymentResult<Void> result = useCase.execute(request("o1", CHECKING, 500_000L, false, false), policy);

        assertEquals(TransferFailure.OTP_REQUIRED, result.getFailure());
        assertEquals(55_255_000L, balance(CHECKING));
    }

    @Test
    public void authFailure_isRecordedAsFailedRow() {
        PaymentResult<Void> exceeded = useCase.fail(request("o2", CHECKING, 500_000L, false, false),
                TransferFailure.OTP_ATTEMPTS_EXCEEDED);
        PaymentResult<Void> face = useCase.fail(request("o3", CHECKING, 12_000_000L, true, false),
                TransferFailure.FACE_VERIFY_FAILED);

        assertEquals(TransferFailure.OTP_ATTEMPTS_EXCEEDED, exceeded.getFailure());
        assertEquals(TransferFailure.FACE_VERIFY_FAILED, face.getFailure());
        assertEquals(TransferFailure.FACE_VERIFY_FAILED, row("o3").getFailure());
        assertEquals(55_255_000L, balance(CHECKING));
    }

    // ---- idempotent ----

    @Test
    public void sameTxnId_isReplayedAndChargedOnce() {
        WithdrawUseCase.Request request = request("dup", CHECKING, 1_000_000L, true, false);

        PaymentResult<Void> first = useCase.execute(request, policy);
        PaymentResult<Void> second = useCase.execute(request, policy);

        assertTrue(first.isSuccess());
        assertTrue(second.isSuccess());
        assertTrue(second.isReplayed());
        assertEquals(54_255_000L, balance(CHECKING));
        assertEquals(1, rowCount("dup"));
        assertEquals(1, ledger.getNotifications(UID).size());
    }

    @Test
    public void replayOfFailedTxnId_staysFailed() {
        WithdrawUseCase.Request request = request("dupf", CHECKING, 900_000_000L, true, true);

        PaymentResult<Void> first = useCase.execute(request, policy);
        PaymentResult<Void> second = useCase.execute(request, policy);

        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, first.getFailure());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, second.getFailure());
        assertTrue(second.isReplayed());
        assertEquals(1, rowCount("dupf"));
        List<Transaction> all = new ArrayList<>(ledger.getTransactions());
        assertEquals(1, all.size());
    }
}
