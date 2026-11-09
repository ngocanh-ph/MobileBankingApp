package com.example.mobilebanking.domain.usecase.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.data.InMemoryTransferLedger;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.model.transaction.TransferRequest;
import com.example.mobilebanking.domain.model.transaction.TransferResult;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

public class TransferUseCaseTest {

    /** Ledger cho test: mở các hàm nạp dữ liệu ban đầu. */
    private static final class TestLedger extends InMemoryTransferLedger {
        void addAccount(Account account) {
            seedAccount(account);
        }
    }

    private static final String SENDER_UID = "u1";
    private static final String RECEIVER_UID = "u2";
    private static final String SENDER_ACCOUNT = "3344345334";
    private static final String SMALL_ACCOUNT = "7788120944";
    private static final String RECEIVER_ACCOUNT = "1122334455";
    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z"); // 10:00 ngày 14/10/2026 giờ VN
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 14);

    private static final Recipient INTERNAL =
            new Recipient("MAV", "MAV Bank", RECEIVER_ACCOUNT, "Trần Minh Khoa");
    private static final Recipient EXTERNAL =
            new Recipient("VCB", "Vietcombank", "998877665544", "Lê Thu Hà");

    private final Policy policy = Policy.simulatedDefault();
    private TestLedger ledger;
    private boolean fault;
    private TransferUseCase useCase;

    @Before
    public void setUp() {
        ledger = new TestLedger();
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 150_000_000L));
        ledger.addAccount(Account.checking(SMALL_ACCOUNT, SENDER_UID, "Thanh toán phụ", 1_000_000L));
        ledger.addAccount(Account.checking(RECEIVER_ACCOUNT, RECEIVER_UID, "Thanh toán chính", 8_000_000L));
        useCase = newUseCase(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private TransferUseCase newUseCase(Clock clock) {
        TransactionService service = new TransactionService(ledger, clock, new TransferLimitRule(policy));
        return new TransferUseCase(ledger, service, clock, () -> fault);
    }

    private static TransferRequest request(String txnId, String from, Recipient to, long amount, boolean otp,
                                           boolean face, boolean newDevice) {
        return new TransferRequest(txnId, SENDER_UID, "PHAM NGOC ANH", from, to, amount, "Tien an trua",
                otp, face, newDevice);
    }

    private static TransferRequest simple(String txnId, Recipient to, long amount) {
        return request(txnId, SENDER_ACCOUNT, to, amount, true, false, false);
    }

    private long balance(String number) {
        return ledger.findAccount(number).getBalance();
    }

    private List<Transaction> rowsOf(String txnId) {
        List<Transaction> rows = new java.util.ArrayList<>();
        for (Transaction t : ledger.getTransactions()) {
            if (t.getTxnId().equals(txnId)) {
                rows.add(t);
            }
        }
        return rows;
    }

    private static Transaction row(List<Transaction> rows, Transaction.Direction direction) {
        for (Transaction t : rows) {
            if (t.getDirection() == direction) {
                return t;
            }
        }
        throw new AssertionError("Không có dòng " + direction);
    }

    // ---- chuyển nội bộ thành công ----

    @Test
    public void internalTransfer_movesMoneyOnBothSides() {
        TransferResult result = useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);

        assertTrue(result.isSuccess());
        assertNull(result.getFailure());
        assertEquals(0L, result.getFee());
        assertEquals(148_000_000L, balance(SENDER_ACCOUNT));
        assertEquals(10_000_000L, balance(RECEIVER_ACCOUNT));
        assertEquals(Long.valueOf(148_000_000L), result.getFromBalanceAfter());
        assertEquals(AuthMethod.OTP, result.getAuthMethod());
    }

    @Test
    public void internalTransfer_updatesDailyUsedOfSenderOnly() {
        useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);

        Account sender = ledger.findAccount(SENDER_ACCOUNT);
        assertEquals(2_000_000L, sender.getEffectiveDailyUsed(TODAY));
        assertEquals(TODAY, sender.getDailyDate());
        assertEquals(0L, ledger.findAccount(RECEIVER_ACCOUNT).getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void internalTransfer_writesBothHistoryRowsWithRefCodeAndBalances() {
        TransferResult result = useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);

        List<Transaction> rows = rowsOf("t1");
        assertEquals(2, rows.size());
        Transaction out = row(rows, Transaction.Direction.OUT);
        Transaction in = row(rows, Transaction.Direction.IN);
        assertEquals(SENDER_ACCOUNT, out.getAccountNumber());
        assertEquals(RECEIVER_ACCOUNT, in.getAccountNumber());
        assertEquals(Transaction.Type.TRANSFER_INTERNAL, out.getType());
        assertEquals(Transaction.Status.SUCCESS, out.getStatus());
        assertEquals(2_000_000L, out.getAmount());
        assertEquals("MAV20261014001", result.getRefCode());
        assertEquals("MAV20261014001", out.getRefCode());
        assertEquals("MAV20261014001", in.getRefCode());
        assertEquals(AuthMethod.OTP, out.getAuthMethod());
        assertEquals(Long.valueOf(148_000_000L), out.getFromBalanceAfter());
        assertEquals(Long.valueOf(10_000_000L), out.getToBalanceAfter());
        assertEquals("Chuyển cho Trần Minh Khoa", out.getDescription());
        assertEquals("Nhận từ PHAM NGOC ANH", in.getDescription());
    }

    @Test
    public void internalTransfer_notifiesSenderAndReceiver() {
        useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);

        List<Notification> sent = ledger.getNotifications(SENDER_UID);
        List<Notification> received = ledger.getNotifications(RECEIVER_UID);
        assertEquals(1, sent.size());
        assertEquals(Notification.Type.TRANSFER_SENT, sent.get(0).getType());
        assertFalse(sent.get(0).isRead());
        assertEquals("Bạn đã chuyển 2.000.000 ₫ cho Trần Minh Khoa.", sent.get(0).getBody());
        assertEquals(1, received.size());
        assertEquals(Notification.Type.TRANSFER_RECEIVED, received.get(0).getType());
        assertEquals("Tài khoản 1122 ••• 455 +2.000.000 ₫ từ PHAM NGOC ANH.", received.get(0).getBody());
    }

    // ---- liên ngân hàng ----

    @Test
    public void externalTransfer_onlyDebitsSenderAndChargesFee() {
        TransferResult result = useCase.execute(simple("t1", EXTERNAL, 5_000_000L), policy);

        assertTrue(result.isSuccess());
        assertEquals(1_100L, result.getFee());
        assertEquals(150_000_000L - 5_000_000L - 1_100L, balance(SENDER_ACCOUNT));
        assertEquals(8_000_000L, balance(RECEIVER_ACCOUNT));
        assertNull(ledger.findAccount("998877665544"));
        // Hạn mức ngày chỉ tính số tiền chuyển, không tính phí
        assertEquals(5_000_000L, ledger.findAccount(SENDER_ACCOUNT).getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void externalTransfer_hasSingleOutRowAndOnlySenderNotification() {
        useCase.execute(simple("t1", EXTERNAL, 5_000_000L), policy);

        List<Transaction> rows = rowsOf("t1");
        assertEquals(1, rows.size());
        Transaction out = rows.get(0);
        assertEquals(Transaction.Direction.OUT, out.getDirection());
        assertEquals(Transaction.Type.TRANSFER_EXTERNAL, out.getType());
        assertEquals(1_100L, out.getFee());
        assertNull(out.getToBalanceAfter());
        assertEquals(1, ledger.getNotifications(SENDER_UID).size());
        assertTrue(ledger.getNotifications(RECEIVER_UID).isEmpty());
    }

    @Test
    public void externalTransfer_feeIs5500FromTenMillionAndNeedsFaceAbove() {
        // Đúng 10.000.000 chưa cần khuôn mặt, phí bậc từ 10 triệu
        TransferResult atThreshold = useCase.execute(simple("t1", EXTERNAL, 10_000_000L), policy);
        assertTrue(atThreshold.isSuccess());
        assertEquals(5_500L, atThreshold.getFee());
        assertEquals(AuthMethod.OTP, atThreshold.getAuthMethod());
        // Trên 10.000.000 thì bắt buộc khuôn mặt
        TransferResult above = useCase.execute(simple("t2", EXTERNAL, 10_000_001L), policy);
        assertEquals(TransferFailure.FACE_REQUIRED, above.getFailure());
    }

    // ---- không đủ số dư, vượt hạn mức ----

    @Test
    public void insufficientBalance_failsWithoutMovingMoney() {
        TransferResult result = useCase.execute(request("t1", SMALL_ACCOUNT, INTERNAL, 2_000_000L, true, true, false), policy);

        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, result.getFailure());
        assertEquals(1_000_000L, balance(SMALL_ACCOUNT));
        assertEquals(8_000_000L, balance(RECEIVER_ACCOUNT));
        assertEquals(0L, ledger.findAccount(SMALL_ACCOUNT).getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void insufficientBalance_isRecordedAsFailedRowWithRefCode() {
        TransferResult result = useCase.execute(request("t1", SMALL_ACCOUNT, INTERNAL, 2_000_000L, true, true, false), policy);

        List<Transaction> rows = rowsOf("t1");
        assertEquals(1, rows.size());
        assertEquals(Transaction.Status.FAILED, rows.get(0).getStatus());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, rows.get(0).getFailure());
        assertEquals(result.getRefCode(), rows.get(0).getRefCode());
        assertTrue(ledger.getNotifications(SENDER_UID).isEmpty());
    }

    @Test
    public void feeCountsTowardsBalance() {
        // Đủ tiền cho số tiền chuyển nhưng không đủ trả thêm phí liên ngân hàng 1.100
        TransferResult result = useCase.execute(request("t1", SMALL_ACCOUNT, EXTERNAL, 1_000_000L, true, false, false), policy);
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, result.getFailure());
        assertEquals(1_000_000L, balance(SMALL_ACCOUNT));
    }

    @Test
    public void dailyLimitExceeded_isRejected() {
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 150_000_000L,
                AccountStatus.ACTIVE, 500_000_000L, 100_000_000L, 95_000_000L, TODAY));

        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 10_000_000L, true, true, false), policy);

        assertEquals(TransferFailure.EXCEEDS_DAILY_LIMIT, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
        assertEquals(95_000_000L, ledger.findAccount(SENDER_ACCOUNT).getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void dailyUsed_resetsWhenDailyDateIsNotToday() {
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 150_000_000L,
                AccountStatus.ACTIVE, 500_000_000L, 100_000_000L, 100_000_000L, TODAY.minusDays(1)));

        TransferResult result = useCase.execute(simple("t1", INTERNAL, 3_000_000L), policy);

        assertTrue(result.isSuccess());
        Account sender = ledger.findAccount(SENDER_ACCOUNT);
        assertEquals(TODAY, sender.getDailyDate());
        assertEquals(3_000_000L, sender.getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void perTransactionLimitExceeded_isRejected() {
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 150_000_000L,
                AccountStatus.ACTIVE, 5_000_000L, 100_000_000L, 0L, null));
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 5_000_001L, true, true, false), policy);
        assertEquals(TransferFailure.EXCEEDS_PER_TXN_LIMIT, result.getFailure());
    }

    @Test
    public void interbankCapIsEnforced() {
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 900_000_000L,
                AccountStatus.ACTIVE, 900_000_000L, 1_000_000_000L, 0L, null));
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, EXTERNAL, 500_000_001L, true, true, false), policy);
        assertEquals(TransferFailure.EXCEEDS_INTERBANK_LIMIT, result.getFailure());
    }

    // ---- idempotency ----

    @Test
    public void resendingSameTxnId_returnsOldResultAndDoesNotChargeTwice() {
        TransferResult first = useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);
        TransferResult second = useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);

        assertSame(first, second);
        assertEquals(148_000_000L, balance(SENDER_ACCOUNT));
        assertEquals(10_000_000L, balance(RECEIVER_ACCOUNT));
        assertEquals(2, rowsOf("t1").size());
        assertEquals(1, ledger.getNotifications(SENDER_UID).size());
        assertEquals(1, ledger.getNotifications(RECEIVER_UID).size());
        assertEquals(2_000_000L, ledger.findAccount(SENDER_ACCOUNT).getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void resendingSameTxnIdWithDifferentAmount_stillReturnsOldResult() {
        TransferResult first = useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);
        TransferResult second = useCase.execute(simple("t1", INTERNAL, 9_000_000L), policy);
        assertSame(first, second);
        assertEquals(148_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void resendingAFailedTxnId_returnsTheSameFailureWithoutNewRecord() {
        TransferResult first = useCase.execute(request("t1", SMALL_ACCOUNT, INTERNAL, 2_000_000L, true, true, false), policy);
        TransferResult second = useCase.execute(request("t1", SMALL_ACCOUNT, INTERNAL, 2_000_000L, true, true, false), policy);
        assertSame(first, second);
        assertEquals(1, rowsOf("t1").size());
    }

    @Test
    public void newTxnId_isANewTransaction() {
        TransferResult first = useCase.execute(simple("t1", INTERNAL, 1_000_000L), policy);
        TransferResult second = useCase.execute(simple("t2", INTERNAL, 1_000_000L), policy);
        assertNotEquals(first.getRefCode(), second.getRefCode());
        assertEquals("MAV20261014001", first.getRefCode());
        assertEquals("MAV20261014002", second.getRefCode());
        assertEquals(148_000_000L, balance(SENDER_ACCOUNT));
    }

    // ---- xác thực ----

    @Test
    public void faceMissing_whenAmountOverTenMillion_isRejected() {
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 12_000_000L, true, false, false), policy);

        assertEquals(TransferFailure.FACE_REQUIRED, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
        assertEquals(8_000_000L, balance(RECEIVER_ACCOUNT));
        assertEquals(Transaction.Status.FAILED, rowsOf("t1").get(0).getStatus());
    }

    @Test
    public void faceProvided_whenAmountOverTenMillion_succeedsWithOtpFace() {
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 12_000_000L, true, true, false), policy);

        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, result.getAuthMethod());
        assertEquals(AuthMethod.OTP_FACE, row(rowsOf("t1"), Transaction.Direction.OUT).getAuthMethod());
        assertEquals(138_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void exactlyTenMillion_needsOnlyOtp() {
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 10_000_000L, true, false, false), policy);
        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.OTP, result.getAuthMethod());
    }

    @Test
    public void newDevice_requiresFaceEvenForSmallAmount() {
        TransferResult rejected = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 1_000L, true, false, true), policy);
        assertEquals(TransferFailure.FACE_REQUIRED, rejected.getFailure());
        TransferResult accepted = useCase.execute(request("t2", SENDER_ACCOUNT, INTERNAL, 1_000L, true, true, true), policy);
        assertTrue(accepted.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, accepted.getAuthMethod());
    }

    // ---- FaceID: giao dịch nhỏ chỉ cần quét mặt (authMethod FACE), giao dịch lớn vẫn cần cả OTP và mặt ----

    @Test
    public void faceOnly_smallTransfer_succeedsWithFaceMethod() {
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 1_000_000L, false, true, false), policy);

        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.FACE, result.getAuthMethod());
        assertEquals(AuthMethod.FACE, row(rowsOf("t1"), Transaction.Direction.OUT).getAuthMethod());
        assertEquals(149_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void faceOnly_atTenMillion_stillAllowedButAboveNeedsOtpToo() {
        assertTrue(useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 10_000_000L, false, true, false), policy).isSuccess());
        TransferResult above = useCase.execute(request("t2", SENDER_ACCOUNT, INTERNAL, 12_000_000L, false, true, false), policy);
        assertEquals(TransferFailure.OTP_REQUIRED, above.getFailure());
        assertEquals(140_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void faceOnly_onNewDevice_isRejectedAsOtpRequired() {
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 1_000L, false, true, true), policy);
        assertEquals(TransferFailure.OTP_REQUIRED, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void faceOnly_whenDailyTotalExceeded_isRejected() {
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 150_000_000L,
                AccountStatus.ACTIVE, 500_000_000L, 1_000_000_000L, 15_000_000L, TODAY));
        TransferResult rejected = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 6_000_000L, false, true, false), policy);
        assertEquals(TransferFailure.OTP_REQUIRED, rejected.getFailure());
    }

    @Test
    public void neitherOtpNorFace_isRejected() {
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 1_000L, false, false, false), policy);
        assertEquals(TransferFailure.OTP_REQUIRED, result.getFailure());
    }

    @Test
    public void dailyTotalOverTwentyMillion_requiresFace() {
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 150_000_000L,
                AccountStatus.ACTIVE, 500_000_000L, 1_000_000_000L, 15_000_000L, TODAY));
        TransferResult rejected = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 6_000_000L, true, false, false), policy);
        assertEquals(TransferFailure.FACE_REQUIRED, rejected.getFailure());
        TransferResult atLimit = useCase.execute(request("t2", SENDER_ACCOUNT, INTERNAL, 5_000_000L, true, false, false), policy);
        assertTrue(atLimit.isSuccess()); // tổng ngày đúng 20 triệu thì chưa cần khuôn mặt
    }

    @Test
    public void otpMissing_isRejected() {
        // Không OTP, không mặt: từ chối. (Chỉ mặt cho giao dịch nhỏ là hợp lệ, xem faceOnly_*.)
        TransferResult result = useCase.execute(request("t1", SENDER_ACCOUNT, INTERNAL, 1_000L, false, false, false), policy);
        assertEquals(TransferFailure.OTP_REQUIRED, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void otpAttemptsExceeded_isRecordedAsFailure() {
        TransferResult result = useCase.fail(simple("t1", INTERNAL, 2_000_000L), policy, TransferFailure.OTP_ATTEMPTS_EXCEEDED);

        assertEquals(TransferFailure.OTP_ATTEMPTS_EXCEEDED, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
        assertEquals(Transaction.Status.FAILED, rowsOf("t1").get(0).getStatus());
        assertSame(result, useCase.fail(simple("t1", INTERNAL, 2_000_000L), policy, TransferFailure.OTP_ATTEMPTS_EXCEEDED));
    }

    // ---- các lỗi khác ----

    @Test
    public void transferToOwnAccount_isRejected() {
        Recipient self = new Recipient("MAV", "MAV Bank", SENDER_ACCOUNT, "PHAM NGOC ANH");
        TransferResult result = useCase.execute(simple("t1", self, 1_000L), policy);
        assertEquals(TransferFailure.SAME_ACCOUNT, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void unknownInternalRecipient_isRejectedBeforeMovingMoney() {
        Recipient ghost = new Recipient("MAV", "MAV Bank", "9999999999", "KHONG TON TAI");
        TransferResult result = useCase.execute(simple("t1", ghost, 1_000L), policy);
        assertEquals(TransferFailure.RECIPIENT_NOT_FOUND, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
    }

    @Test
    public void accountOfSomeoneElse_isRejected() {
        TransferRequest request = new TransferRequest("t1", "intruder", "KE LA MAT", SENDER_ACCOUNT, INTERNAL, 1_000L,
                "", true, true, false);
        TransferResult result = useCase.execute(request, policy);
        assertEquals(TransferFailure.ACCOUNT_NOT_FOUND, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
        assertTrue("Không tạo dòng lịch sử trong tài khoản của người khác", rowsOf("t1").isEmpty());
    }

    @Test
    public void frozenSourceAccount_isRejected() {
        ledger.addAccount(Account.checking(SENDER_ACCOUNT, SENDER_UID, "Thanh toán dự phòng", 150_000_000L,
                AccountStatus.FROZEN, 500_000_000L, 1_000_000_000L, 0L, null));
        TransferResult result = useCase.execute(simple("t1", INTERNAL, 1_000L), policy);
        assertEquals(TransferFailure.ACCOUNT_NOT_ACTIVE, result.getFailure());
    }

    @Test
    public void simulatedSystemError_failsWithoutMovingMoney() {
        fault = true;
        TransferResult result = useCase.execute(simple("t1", INTERNAL, 2_000_000L), policy);

        assertEquals(TransferFailure.SYSTEM_ERROR, result.getFailure());
        assertEquals(150_000_000L, balance(SENDER_ACCOUNT));
        assertEquals(8_000_000L, balance(RECEIVER_ACCOUNT));
        assertNotNull(result.getRefCode());
    }

    // ---- mã tham chiếu ----

    @Test
    public void refCodeSequence_restartsOnANewDay() {
        useCase.execute(simple("t1", INTERNAL, 1_000L), policy);
        useCase.execute(simple("t2", INTERNAL, 1_000L), policy);
        TransferUseCase nextDay = newUseCase(Clock.fixed(NOW.plusSeconds(24 * 60 * 60), ZoneOffset.UTC));
        TransferResult result = nextDay.execute(simple("t3", INTERNAL, 1_000L), policy);
        assertEquals("MAV20261015001", result.getRefCode());
    }

    private static void assertSame(Object expected, Object actual) {
        org.junit.Assert.assertSame(expected, actual);
    }
}
