package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.firebase.DocRunner;
import com.example.mobilebanking.data.firebase.DocStore;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.testing.InMemoryDocRunner;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountStatus;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.domain.model.banking.Notification;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.model.banking.Recipient;
import com.example.mobilebanking.domain.model.identity.Role;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.domain.model.banking.TransferRequest;
import com.example.mobilebanking.domain.model.banking.TransferResult;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.banking.LedgerUnavailableException;
import com.example.mobilebanking.domain.rules.banking.TransferLimitRule;
import com.example.mobilebanking.domain.model.banking.PaymentCommand;
import com.example.mobilebanking.domain.model.banking.PaymentResult;
import com.example.mobilebanking.domain.usecase.banking.TransactionService;
import com.example.mobilebanking.domain.usecase.banking.TransferUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Sổ cái Firestore chạy trên Firestore giả ({@link InMemoryDocRunner}) với cùng use case và TransactionService như bản
 * mock: kiểm tra document sinh ra khớp Data Model B4, tiền bảo toàn, idempotent theo txnId, chạy lại an toàn khi tranh
 * chấp, và hai "thiết bị" cùng trừ một tài khoản không làm sai số dư.
 */
public class FirestoreTransferLedgerTest {

    private static final String SENDER = "u1";
    private static final String RECEIVER = "u2";
    private static final String FROM = "3344345334";
    private static final String TO = "1122334455";
    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z"); // 10:00 ngày 14/10/2026 giờ VN

    private static final Recipient INTERNAL = new Recipient("MAV", "MAV Bank", TO, "Trần Minh Khoa");
    private static final Recipient EXTERNAL = new Recipient("VCB", "Vietcombank", "998877665544", "Lê Thu Hà");

    private final Policy policy = Policy.simulatedDefault();
    private InMemoryDocRunner runner;
    private FirestoreTransferLedger ledger;
    private TransactionService service;
    private TransferUseCase useCase;

    @Before
    public void setUp() {
        runner = new InMemoryDocRunner();
        putAccount(Account.checking(FROM, SENDER, "Thanh toán chính", 150_000_000L));
        putAccount(Account.checking(TO, RECEIVER, "Thanh toán chính", 8_000_000L));
        build(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void build(Clock clock) {
        User actor = new User(SENDER, "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER, "0012345");
        ledger = new FirestoreTransferLedger(runner, clock, () -> actor, () -> "device-1");
        service = new TransactionService(ledger, clock, new TransferLimitRule(policy));
        useCase = new TransferUseCase(ledger, service, clock, () -> false);
    }

    private void putAccount(Account account) {
        runner.put("accounts/" + account.getNumber(), FirestoreMappers.accountDoc(account, NOW));
    }

    private Account account(String number) {
        return FirestoreMappers.account(number, runner.doc("accounts/" + number));
    }

    private static TransferRequest request(String txnId, Recipient to, long amount) {
        return new TransferRequest(txnId, SENDER, "PHAM NGOC ANH", FROM, to, amount, "Tien an trua", true, false,
                false);
    }

    // ---- Chuyển nội bộ: một document, hai phía, bảo toàn tiền ----

    @Test
    public void internalTransfer_writesOneTransactionDocWithBothSidesAndConservesMoney() {
        TransferResult result = useCase.execute(request("t1", INTERNAL, 2_000_000L), policy);

        assertTrue(result.isSuccess());
        assertEquals(148_000_000L, account(FROM).getBalance());
        assertEquals(10_000_000L, account(TO).getBalance());

        Map<String, Object> doc = runner.doc("transactions/t1");
        assertEquals("TRANSFER_INTERNAL", doc.get("type"));
        assertEquals(FROM, doc.get("fromAccount"));
        assertEquals(TO, doc.get("toAccount"));
        assertEquals(2_000_000L, doc.get("amount"));
        assertEquals(0L, doc.get("fee"));
        assertEquals(148_000_000L, doc.get("fromBalanceAfter"));
        assertEquals(10_000_000L, doc.get("toBalanceAfter"));
        assertEquals("SUCCESS", doc.get("status"));
        assertEquals("OTP", doc.get("authMethod"));
        assertEquals("device-1", doc.get("deviceId"));
        assertEquals("2026-10-14", doc.get("day"));
        assertEquals("MAV", doc.get("toBankCode"));
        assertEquals(java.util.Arrays.asList(FROM, TO), doc.get("accountIds"));
        Set<Object> participants = new HashSet<>((List<?>) doc.get("participantUids"));
        assertTrue(participants.contains(SENDER) && participants.contains(RECEIVER));
        assertTrue(((String) doc.get("refCode")).matches("MAV20261014\\d{6}"));

        // tổng tiền ra = tổng tiền vào + phí
        long out = 150_000_000L - account(FROM).getBalance();
        long in = account(TO).getBalance() - 8_000_000L;
        assertEquals(in + (Long) doc.get("fee"), out);

        // cùng giao dịch: lastTxnId, hạn mức ngày, mã tham chiếu, audit và thông báo cho người nhận
        assertEquals("t1", runner.doc("accounts/" + FROM).get("lastTxnId"));
        assertEquals("t1", runner.doc("accounts/" + TO).get("lastTxnId"));
        assertEquals(2_000_000L, account(FROM).getDailyUsed());
        assertEquals(0L, account(TO).getDailyUsed());
        assertEquals("t1", runner.doc("refCodes/" + doc.get("refCode")).get("txnId"));
        Map<String, Object> audit = runner.doc("auditLogs/txn-t1");
        assertEquals("TRANSFER", audit.get("action"));
        assertEquals(SENDER, audit.get("actorUid"));
        assertEquals("CUSTOMER", audit.get("actorRole"));
        assertEquals(1, runner.count("users/" + RECEIVER + "/notifications/"));
        assertEquals(1, runner.count("users/" + SENDER + "/notifications/"));
        Notification received = FirestoreMappers.notification("ntf-t1-received",
                runner.doc("users/" + RECEIVER + "/notifications/ntf-t1-received"));
        assertEquals(Notification.Type.TRANSFER_RECEIVED, received.getType());
    }

    @Test
    public void internalTransfer_commitsEveryDocumentInOneAtomicBatch() {
        useCase.execute(request("t1", INTERNAL, 2_000_000L), policy);
        // 2 account + giao dịch + refCode + audit + 2 thông báo, tất cả trong một lần commit
        assertEquals(7, runner.lastCommittedPaths.size());
        assertTrue(runner.lastCommittedPaths.contains("transactions/t1"));
        assertTrue(runner.lastCommittedPaths.contains("accounts/" + FROM));
        assertTrue(runner.lastCommittedPaths.contains("accounts/" + TO));
    }

    @Test
    public void sameTxnIdReturnsOldResultAndDoesNotMoveMoneyTwice() {
        TransferResult first = useCase.execute(request("t1", INTERNAL, 2_000_000L), policy);
        int writesAfterFirst = runner.count("");
        TransferResult again = useCase.execute(request("t1", INTERNAL, 2_000_000L), policy);

        assertEquals(first.getRefCode(), again.getRefCode());
        assertEquals(first.getStatus(), again.getStatus());
        assertEquals(first.getFromBalanceAfter(), again.getFromBalanceAfter());
        assertEquals(148_000_000L, account(FROM).getBalance());
        assertEquals(10_000_000L, account(TO).getBalance());
        assertEquals(writesAfterFirst, runner.count(""));
    }

    @Test
    public void externalTransfer_debitsSenderWithFeeAndDoesNotTouchAnyOtherAccount() {
        TransferResult result = useCase.execute(request("t2", EXTERNAL, 5_000_000L), policy);

        assertTrue(result.isSuccess());
        assertEquals(1_100L, result.getFee());
        assertEquals(150_000_000L - 5_000_000L - 1_100L, account(FROM).getBalance());
        assertEquals(8_000_000L, account(TO).getBalance());
        Map<String, Object> doc = runner.doc("transactions/t2");
        assertEquals("TRANSFER_EXTERNAL", doc.get("type"));
        assertNull(doc.get("toAccount"));
        assertEquals("VCB", doc.get("toBankCode"));
        assertEquals(1_100L, doc.get("fee"));
        assertNull(runner.doc("accounts/" + TO).get("lastTxnId"));
    }

    // ---- Lỗi nghiệp vụ ----

    @Test
    public void insufficientFunds_isRecordedAsFailedAndMovesNothing() {
        putAccount(Account.checking("7788120944", SENDER, "Thanh toán phụ", 1_000_000L));
        TransferRequest request = new TransferRequest("t3", SENDER, "PHAM NGOC ANH", "7788120944", INTERNAL,
                2_000_000L, "", true, false, false);

        TransferResult result = useCase.execute(request, policy);

        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, result.getFailure());
        assertEquals(1_000_000L, account("7788120944").getBalance());
        assertEquals(8_000_000L, account(TO).getBalance());
        Map<String, Object> doc = runner.doc("transactions/t3");
        assertEquals("FAILED", doc.get("status"));
        assertEquals("INSUFFICIENT_BALANCE", doc.get("failure"));
        assertFalse(runner.exists("auditLogs/txn-t3"));
        assertNull(runner.doc("accounts/7788120944").get("lastTxnId"));
        // gửi lại cùng txnId vẫn là lỗi cũ
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, useCase.execute(request, policy).getFailure());
    }

    @Test
    public void frozenSourceAccountIsRejectedBeforeAnyMoneyMoves() {
        putAccount(Account.checking("7788120944", SENDER, "Thanh toán phụ", 9_000_000L, AccountStatus.FROZEN,
                50_000_000L, 100_000_000L, 0L, null));
        TransferRequest request = new TransferRequest("t4", SENDER, "PHAM NGOC ANH", "7788120944", INTERNAL,
                1_000_000L, "", true, false, false);

        TransferResult result = useCase.execute(request, policy);

        assertEquals(TransferFailure.ACCOUNT_NOT_ACTIVE, result.getFailure());
        assertEquals(9_000_000L, account("7788120944").getBalance());
    }

    @Test
    public void missingOtpIsRecordedAsFailedWithoutTouchingBalance() {
        TransferRequest noOtp = new TransferRequest("t5", SENDER, "PHAM NGOC ANH", FROM, INTERNAL, 1_000_000L, "",
                false, false, false);
        TransferResult result = useCase.execute(noOtp, policy);
        assertEquals(TransferFailure.OTP_REQUIRED, result.getFailure());
        assertEquals(150_000_000L, account(FROM).getBalance());
        assertEquals("FAILED", runner.doc("transactions/t5").get("status"));
    }

    @Test
    public void dailyLimitCountsInsideTheTransactionAndResetsNextDay() {
        putAccount(Account.checking("7788120944", SENDER, "Thanh toán phụ", 50_000_000L, AccountStatus.ACTIVE,
                10_000_000L, 10_000_000L, 0L, null));
        TransferRequest first = new TransferRequest("d1", SENDER, "PHAM NGOC ANH", "7788120944", INTERNAL,
                6_000_000L, "", true, false, false);
        TransferRequest second = new TransferRequest("d2", SENDER, "PHAM NGOC ANH", "7788120944", INTERNAL,
                6_000_000L, "", true, false, false);

        assertTrue(useCase.execute(first, policy).isSuccess());
        assertEquals(6_000_000L, account("7788120944").getDailyUsed());
        TransferResult blocked = useCase.execute(second, policy);
        assertEquals(TransferFailure.EXCEEDS_DAILY_LIMIT, blocked.getFailure());
        assertEquals(44_000_000L, account("7788120944").getBalance());

        // sang ngày mới (15/10): dailyUsed tự về 0 nên giao dịch cùng cỡ đi được
        build(Clock.fixed(NOW.plusSeconds(24 * 3600), ZoneOffset.UTC));
        TransferRequest nextDay = new TransferRequest("d3", SENDER, "PHAM NGOC ANH", "7788120944", INTERNAL,
                6_000_000L, "", true, false, false);
        assertTrue(useCase.execute(nextDay, policy).isSuccess());
        Account after = account("7788120944");
        assertEquals(6_000_000L, after.getDailyUsed());
        assertEquals("2026-10-15", runner.doc("accounts/7788120944").get("dailyDate"));
        assertEquals(38_000_000L, after.getBalance());
    }

    // ---- Tranh chấp ----

    @Test
    public void conflictRetryRerunsTheWholeBlockAndAppliesTheTransferOnce() {
        runner.forcedConflicts = 2;

        TransferResult result = useCase.execute(request("c1", INTERNAL, 2_000_000L), policy);

        assertTrue(result.isSuccess());
        assertEquals(3, runner.attempts);
        assertEquals(148_000_000L, account(FROM).getBalance());
        assertEquals(10_000_000L, account(TO).getBalance());
        assertEquals(1, runner.count("transactions/"));
        assertEquals(1, runner.count("users/" + RECEIVER + "/notifications/"));
    }

    @Test
    public void twoDevicesSpendingTheSameBalanceCannotBothSucceed() {
        putAccount(Account.checking("7788120944", SENDER, "Thanh toán phụ", 5_000_000L));
        TransferRequest deviceA = new TransferRequest("A", SENDER, "PHAM NGOC ANH", "7788120944", INTERNAL,
                4_000_000L, "", true, false, false);
        TransferRequest deviceB = new TransferRequest("B", SENDER, "PHAM NGOC ANH", "7788120944", EXTERNAL,
                4_000_000L, "", true, false, false);
        TransferResult[] resultB = new TransferResult[1];
        // Thiết bị B commit xong GIỮA lúc thiết bị A đã đọc số dư 5.000.000 và chưa commit
        runner.beforeCommit = () -> resultB[0] = useCase.execute(deviceB, policy);

        TransferResult resultA = useCase.execute(deviceA, policy);

        assertTrue(resultB[0].isSuccess());
        assertFalse(resultA.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, resultA.getFailure());
        long balance = account("7788120944").getBalance();
        assertEquals(5_000_000L - 4_000_000L - 1_100L, balance);
        assertTrue(balance >= 0);
        // người nhận nội bộ không được cộng tiền của giao dịch A
        assertEquals(8_000_000L, account(TO).getBalance());
    }

    @Test
    public void twoDevicesSendingToTheSameReceiverBothCreditIt() {
        putAccount(Account.checking("7788120944", SENDER, "Thanh toán phụ", 20_000_000L));
        TransferRequest deviceA = new TransferRequest("A", SENDER, "PHAM NGOC ANH", "7788120944", INTERNAL,
                3_000_000L, "", true, false, false);
        TransferRequest deviceB = new TransferRequest("B", SENDER, "PHAM NGOC ANH", FROM, INTERNAL,
                2_000_000L, "", true, false, false);
        runner.beforeCommit = () -> assertTrue(useCase.execute(deviceB, policy).isSuccess());

        assertTrue(useCase.execute(deviceA, policy).isSuccess());

        // 8.000.000 + 3.000.000 + 2.000.000: không mất cập nhật nào của người nhận
        assertEquals(13_000_000L, account(TO).getBalance());
        assertEquals(17_000_000L, account("7788120944").getBalance());
        assertEquals(148_000_000L, account(FROM).getBalance());
    }

    @Test
    public void unavailableLedgerYieldsUnavailableInsteadOfCrashing() {
        DocRunner broken = new DocRunner() {
            @Override
            public <T> T run(java.util.function.Function<DocStore, T> work) {
                throw new LedgerUnavailableException(new java.io.IOException("offline"));
            }

            @Override
            public Map<String, Object> read(String path) {
                return null;
            }

            @Override
            public List<Entry> list(String collectionPath) {
                return java.util.Collections.emptyList();
            }
        };
        FirestoreTransferLedger offline = new FirestoreTransferLedger(broken, Clock.fixed(NOW, ZoneOffset.UTC),
                () -> null, () -> "d");
        TransactionService offlineService = new TransactionService(offline, Clock.fixed(NOW, ZoneOffset.UTC),
                new TransferLimitRule(policy));

        TransferResult result = offlineService.transfer(request("o1", INTERNAL, 1_000_000L), 0L, AuthMethod.OTP);

        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.UNAVAILABLE, result.getFailure());
    }

    // ---- Nạp, rút, thanh toán ----

    @Test
    public void deposit_creditsOneSideAndIsIdempotent() {
        Transaction first = service.deposit("init-3344345334", FROM, 1_000_000L, "Nạp ban đầu", AuthMethod.OFFICER);
        Transaction again = service.deposit("init-3344345334", FROM, 1_000_000L, "Nạp ban đầu", AuthMethod.OFFICER);

        assertEquals(first.getRefCode(), again.getRefCode());
        assertEquals(151_000_000L, account(FROM).getBalance());
        Map<String, Object> doc = runner.doc("transactions/init-3344345334");
        assertEquals("DEPOSIT", doc.get("type"));
        assertNull(doc.get("fromAccount"));
        assertEquals(FROM, doc.get("toAccount"));
        assertEquals(151_000_000L, doc.get("toBalanceAfter"));
        assertEquals("init-3344345334", runner.doc("accounts/" + FROM).get("lastTxnId"));
        assertEquals(Transaction.Direction.IN, again.getDirection());
        assertEquals("init-3344345334-in", again.getId());
    }

    @Test
    public void withdraw_debitsWithoutCountingTowardDailyLimitAndFailsWhenBalanceIsShort() {
        Transaction ok = service.withdraw("w1", FROM, 10_000_000L, "Rút tiền mặt", AuthMethod.OFFICER);
        assertEquals(Transaction.Status.SUCCESS, ok.getStatus());
        assertEquals(140_000_000L, account(FROM).getBalance());
        assertEquals(0L, account(FROM).getDailyUsed());
        assertEquals("WITHDRAW", runner.doc("transactions/w1").get("type"));
        assertEquals(Long.valueOf(140_000_000L), ok.getFromBalanceAfter());

        Transaction tooMuch = service.withdraw("w2", FROM, 999_000_000L, "Rút tiền mặt", AuthMethod.OFFICER);
        assertEquals(Transaction.Status.FAILED, tooMuch.getStatus());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, tooMuch.getFailure());
        assertEquals(140_000_000L, account(FROM).getBalance());
        assertEquals(ok.getRefCode(), service.withdraw("w1", FROM, 10_000_000L, "Rút tiền mặt", AuthMethod.OFFICER)
                .getRefCode());
    }

    @Test
    public void pay_debitsOnceEvenIfTheBlockIsRetried() {
        AtomicInteger fulfilled = new AtomicInteger();
        PaymentCommand command = new PaymentCommand("p1", SENDER, FROM, 842_000L, 0L,
                Transaction.Type.BILL_PAYMENT, "Tiền điện EVN", "ord-p1", AuthMethod.OTP);
        runner.forcedConflicts = 1;

        PaymentResult<String> result = service.pay(command, () -> {
            fulfilled.incrementAndGet();
            return "ok";
        });

        assertTrue(result.isSuccess());
        assertEquals(2, fulfilled.get()); // nhà cung cấp phải idempotent theo mã đơn
        assertEquals(150_000_000L - 842_000L, account(FROM).getBalance());
        Map<String, Object> doc = runner.doc("transactions/p1");
        assertEquals("BILL_PAYMENT", doc.get("type"));
        assertEquals("ord-p1", doc.get("orderId"));
        assertNull(doc.get("toAccount"));
        assertEquals("TRANSACTION", runner.doc("auditLogs/txn-p1").get("action"));

        PaymentResult<String> replay = service.pay(command, () -> "must-not-run");
        assertTrue(replay.isReplayed());
        assertEquals(150_000_000L - 842_000L, account(FROM).getBalance());
    }

    // ---- Mã tham chiếu duy nhất ----

    @Test
    public void refCodesAreUniqueAndStablePerTxnId() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 40; i++) {
            TransferResult result = useCase.execute(request("u" + i, EXTERNAL, 1_000L), policy);
            assertTrue(result.isSuccess());
            assertTrue("mã trùng: " + result.getRefCode(), codes.add(result.getRefCode()));
        }
        assertEquals(40, runner.count("refCodes/"));
    }

    @Test
    public void refCodeCollisionWithAnotherTransactionRehashesToAFreeCode() {
        String wanted = ledger.newRefCode(java.time.LocalDate.of(2026, 10, 14), "victim");
        runner.put("refCodes/" + wanted, java.util.Collections.<String, Object>singletonMap("txnId", "other"));

        String code = ledger.newRefCode(java.time.LocalDate.of(2026, 10, 14), "victim");

        assertNotEquals(wanted, code);
        assertTrue(code.matches("MAV20261014\\d{6}"));
    }

    @Test
    public void lineIdsAreRebuiltFromTheDocumentForFindTransaction() {
        useCase.execute(request("t1", INTERNAL, 2_000_000L), policy);
        Transaction out = ledger.findTransaction("t1-out");
        Transaction in = ledger.findTransaction("t1-in");
        assertNotNull(out);
        assertNotNull(in);
        assertEquals(Transaction.Direction.OUT, out.getDirection());
        assertEquals(Transaction.Direction.IN, in.getDirection());
        assertEquals(FROM, out.getAccountNumber());
        assertEquals(TO, in.getAccountNumber());
        assertEquals(out.getRefCode(), in.getRefCode());
        assertEquals("Chuyển cho Trần Minh Khoa", out.getDescription());
        assertEquals("Nhận từ PHAM NGOC ANH", in.getDescription());
        assertNull(ledger.findTransaction("nope-out"));
    }
}
