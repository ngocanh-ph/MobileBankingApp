package com.example.mobilebanking.domain.usecase.service;

import com.example.mobilebanking.domain.model.service.CatalogItem;
import com.example.mobilebanking.domain.model.service.Order;
import com.example.mobilebanking.domain.model.service.OrderStatus;
import com.example.mobilebanking.domain.model.service.ProviderException;
import com.example.mobilebanking.domain.model.service.Quote;
import com.example.mobilebanking.domain.model.service.ServiceType;
import com.example.mobilebanking.domain.model.service.UtilityRequest;
import com.example.mobilebanking.domain.repository.service.UtilityProviders;
import com.example.mobilebanking.domain.usecase.banking.TransactionService;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.testing.InMemoryTransferLedger;
import com.example.mobilebanking.data.service.MockBillProvider;
import com.example.mobilebanking.data.service.MockCatalogProvider;
import com.example.mobilebanking.testing.MockOrderRepository;
import com.example.mobilebanking.data.service.MockTopupProvider;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountStatus;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.domain.model.banking.Notification;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.domain.rules.banking.TransferLimitRule;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class PayUtilityUseCaseTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-17T03:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 17);
    private static final String OWNER = "cus-0901234567";
    private static final String ACCOUNT = "3344345334";
    private static final Policy POLICY = Policy.simulatedDefault();

    private InMemoryTransferLedger ledger;
    private MockOrderRepository orders;
    private MockCatalogProvider catalog;
    private PayUtilityUseCase useCase;

    @Before
    public void setUp() {
        ledger = new InMemoryTransferLedger();
        orders = new MockOrderRepository();
        catalog = new MockCatalogProvider(CLOCK, new Random(3));
        TransactionService service = new TransactionService(ledger, CLOCK, new TransferLimitRule(POLICY));
        useCase = new PayUtilityUseCase(ledger, service,
                new UtilityProviders(new MockBillProvider(), new MockTopupProvider(), catalog), orders, CLOCK);
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 5_000_000L));
    }

    private static UtilityRequest bill(ServiceType type, String code) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.CUSTOMER_CODE, code);
        return new UtilityRequest(type, params);
    }

    private static UtilityRequest item(ServiceType type, String id, int qty) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, id);
        params.put(UtilityRequest.QTY, Integer.toString(qty));
        return new UtilityRequest(type, params);
    }

    private static UtilityRequest topup(String phone) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.CARRIER, "VIETTEL");
        params.put(UtilityRequest.PHONE, phone);
        params.put(UtilityRequest.DENOMINATION, "100000");
        return new UtilityRequest(ServiceType.PHONE_TOPUP, params);
    }

    private PayUtilityUseCase.Request request(String txnId, UtilityRequest utility) {
        return new PayUtilityUseCase.Request(txnId, OWNER, ACCOUNT, utility, true, false, false);
    }

    private long balance() {
        return ledger.findAccount(ACCOUNT).getBalance();
    }

    // ---- Thanh toán hóa đơn ----

    @Test
    public void payElectricity_debitsExactAmountCreatesOrderAndRecordsTransaction() {
        PayUtilityUseCase.Outcome outcome = useCase.execute(
                request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        assertTrue(outcome.isSuccess());
        assertEquals(5_000_000L - 842_000L, balance());

        Order order = outcome.getOrder();
        assertEquals(OrderStatus.SUCCESS, order.getStatus());
        assertEquals(ServiceType.ELECTRICITY, order.getServiceType());
        assertEquals(842_000L, order.getAmount());
        assertEquals("t1", order.getTxnId());
        assertEquals(OWNER, order.getOwnerUid());
        assertEquals("Phạm Ngọc Anh", order.getPayload().get("customerName"));
        assertNull(order.getTicketCode());
        assertSame(order, orders.findByTxnId("t1"));

        Transaction tx = outcome.getTransaction();
        assertEquals(Transaction.Type.BILL_PAYMENT, tx.getType());
        assertEquals(Transaction.Direction.OUT, tx.getDirection());
        assertEquals(Transaction.Status.SUCCESS, tx.getStatus());
        assertEquals(842_000L, tx.getAmount());
        assertEquals(0L, tx.getFee());
        assertEquals(order.getId(), tx.getOrderId());
        assertEquals(AuthMethod.OTP, tx.getAuthMethod());
        assertEquals(Long.valueOf(5_000_000L - 842_000L), tx.getFromBalanceAfter());
        assertNotNull(tx.getRefCode());
        assertEquals("Tiền điện EVN", tx.getDescription());

        List<Notification> notifications = ledger.getNotifications(OWNER);
        assertEquals(1, notifications.size());
        assertEquals(Notification.Type.PAYMENT_SENT, notifications.get(0).getType());
        // Hạn mức ngày bị dùng như mọi dòng tiền chuẩn
        assertEquals(842_000L, ledger.findAccount(ACCOUNT).getEffectiveDailyUsed(TODAY));
    }

    @Test
    public void unknownBillCode_failsWithoutOrderTransactionOrDebit() {
        PayUtilityUseCase.Outcome outcome = useCase.execute(
                request("t1", bill(ServiceType.ELECTRICITY, "PE9999999999")), POLICY);
        assertFalse(outcome.isSuccess());
        assertEquals(TransferFailure.ITEM_NOT_FOUND, outcome.getFailure());
        assertEquals(5_000_000L, balance());
        assertNull(orders.findByTxnId("t1"));
        assertTrue(ledger.getTransactions().isEmpty());
    }

    @Test
    public void insufficientBalance_createsNoOrderDebitsNothingAndKeepsBillPayable() {
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 100_000L));
        PayUtilityUseCase.Outcome outcome = useCase.execute(
                request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        assertFalse(outcome.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, outcome.getFailure());
        assertEquals(100_000L, balance());
        assertNull(orders.findByTxnId("t1"));
        assertTrue(orders.findByOwner(OWNER).isEmpty());
        // Có ghi giao dịch FAILED để hiện trong lịch sử, không gắn đơn
        Transaction failed = ledger.getTransactions().get(0);
        assertEquals(Transaction.Status.FAILED, failed.getStatus());
        assertNull(failed.getOrderId());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, failed.getFailure());
        // Hóa đơn chưa bị đánh dấu đã thanh toán (fulfill chưa chạy)
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 2_000_000L));
        assertTrue(useCase.execute(request("t2", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY).isSuccess());
    }

    @Test
    public void sameTxnIdTwice_chargesOnceAndReturnsSameOrder() {
        PayUtilityUseCase.Outcome first = useCase.execute(
                request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        PayUtilityUseCase.Outcome second = useCase.execute(
                request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        assertTrue(second.isSuccess());
        assertEquals(first.getOrder().getId(), second.getOrder().getId());
        assertEquals(5_000_000L - 842_000L, balance());
        assertEquals(1, ledger.getTransactions().size());
        assertEquals(1, orders.findByOwner(OWNER).size());
        assertEquals(1, ledger.getNotifications(OWNER).size());
    }

    @Test
    public void failedTxnIdReplayedReturnsSameFailureWithoutSecondRecord() {
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 100_000L));
        useCase.execute(request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        // Nạp thêm tiền nhưng gửi lại đúng txnId cũ: vẫn là kết quả cũ, phải dùng txnId mới để thử lại
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 9_000_000L));
        PayUtilityUseCase.Outcome replay = useCase.execute(
                request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        assertFalse(replay.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, replay.getFailure());
        assertEquals(1, ledger.getTransactions().size());
        assertEquals(9_000_000L, balance());
    }

    @Test
    public void paidBillCannotBePaidWithAnotherTxnId() {
        useCase.execute(request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        PayUtilityUseCase.Outcome again = useCase.execute(
                request("t2", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        assertEquals(TransferFailure.ALREADY_PAID, again.getFailure());
        assertEquals(5_000_000L - 842_000L, balance());
    }

    // ---- Xác thực theo BiometricRule ----

    @Test
    public void withoutSmartOtp_failsWithOtpRequiredAndNoDebit() {
        PayUtilityUseCase.Request noOtp = new PayUtilityUseCase.Request("t1", OWNER, ACCOUNT,
                bill(ServiceType.ELECTRICITY, "PE0123456789"), false, false, false);
        PayUtilityUseCase.Outcome outcome = useCase.execute(noOtp, POLICY);
        assertEquals(TransferFailure.OTP_REQUIRED, outcome.getFailure());
        assertEquals(5_000_000L, balance());
        assertNull(orders.findByTxnId("t1"));
    }

    @Test
    public void dailyTotalOverThreshold_requiresFaceThenSucceedsWithOtpFace() {
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 50_000_000L, AccountStatus.ACTIVE,
                500_000_000L, 1_000_000_000L, 19_500_000L, TODAY));
        UtilityRequest hotel = item(ServiceType.HOTEL, "HT-MUONGTHANH", 1);
        PayUtilityUseCase.Outcome noFace = useCase.execute(request("t1", hotel), POLICY);
        assertEquals(TransferFailure.FACE_REQUIRED, noFace.getFailure());
        assertEquals(50_000_000L, balance());
        assertEquals(6, catalog.getItems(ServiceType.HOTEL).get(0).getStock());

        PayUtilityUseCase.Request withFace = new PayUtilityUseCase.Request("t2", OWNER, ACCOUNT, hotel, true, true,
                false);
        PayUtilityUseCase.Outcome ok = useCase.execute(withFace, POLICY);
        assertTrue(ok.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, ok.getTransaction().getAuthMethod());
        assertEquals(50_000_000L - 1_350_000L, balance());
    }

    @Test
    public void newDevice_requiresFace() {
        PayUtilityUseCase.Request newDevice = new PayUtilityUseCase.Request("t1", OWNER, ACCOUNT,
                bill(ServiceType.ELECTRICITY, "PE0123456789"), true, false, true);
        assertEquals(TransferFailure.FACE_REQUIRED, useCase.execute(newDevice, POLICY).getFailure());
        assertEquals(5_000_000L, balance());
    }

    // ---- Tài khoản và hạn mức ----

    @Test
    public void accountOfSomeoneElse_isRejected() {
        PayUtilityUseCase.Request other = new PayUtilityUseCase.Request("t1", "cus-other", ACCOUNT,
                bill(ServiceType.ELECTRICITY, "PE0123456789"), true, false, false);
        assertEquals(TransferFailure.ACCOUNT_NOT_FOUND, useCase.execute(other, POLICY).getFailure());
        assertEquals(5_000_000L, balance());
        assertNull(orders.findByTxnId("t1"));
    }

    @Test
    public void frozenAccount_cannotPay() {
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 5_000_000L, AccountStatus.FROZEN,
                500_000_000L, 1_000_000_000L, 0, null));
        PayUtilityUseCase.Outcome outcome = useCase.execute(
                request("t1", bill(ServiceType.ELECTRICITY, "PE0123456789")), POLICY);
        assertEquals(TransferFailure.ACCOUNT_NOT_ACTIVE, outcome.getFailure());
        assertEquals(5_000_000L, balance());
    }

    @Test
    public void perTransactionLimit_blocksPaymentWithoutOrder() {
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 9_000_000L, AccountStatus.ACTIVE,
                1_000_000L, 1_000_000_000L, 0, null));
        PayUtilityUseCase.Outcome outcome = useCase.execute(
                request("t1", item(ServiceType.HOTEL, "HT-MUONGTHANH", 1)), POLICY);
        assertEquals(TransferFailure.EXCEEDS_PER_TXN_LIMIT, outcome.getFailure());
        assertEquals(9_000_000L, balance());
        assertEquals(6, catalog.getItems(ServiceType.HOTEL).get(0).getStock());
    }

    // ---- Nạp điện thoại, vé và hàng ----

    @Test
    public void phoneTopup_isRecordedAsTopupTransaction() {
        PayUtilityUseCase.Outcome outcome = useCase.execute(request("t1", topup("0901 234 567")), POLICY);
        assertTrue(outcome.isSuccess());
        assertEquals(Transaction.Type.TOPUP, outcome.getTransaction().getType());
        assertEquals(4_900_000L, balance());
        assertEquals("0901234567", outcome.getOrder().getPayload().get(UtilityRequest.PHONE));
        assertEquals("Nạp tiền Viettel 0901234567", outcome.getTransaction().getDescription());
    }

    @Test
    public void invalidPhone_failsWithoutDebit() {
        PayUtilityUseCase.Outcome outcome = useCase.execute(request("t1", topup("123")), POLICY);
        assertFalse(outcome.isSuccess());
        assertEquals(TransferFailure.AMOUNT_INVALID, outcome.getFailure());
        assertEquals(5_000_000L, balance());
    }

    @Test
    public void flight_issuesTicketCodeAndConsumesStock() {
        String id = catalog.getItems(ServiceType.FLIGHT).get(0).getId();
        PayUtilityUseCase.Outcome outcome = useCase.execute(request("t1", item(ServiceType.FLIGHT, id, 1)), POLICY);
        assertTrue(outcome.isSuccess());
        assertEquals(Transaction.Type.CHECKOUT, outcome.getTransaction().getType());
        assertTrue(outcome.getOrder().getTicketCode().startsWith("FL-"));
        assertEquals(5_000_000L - 1_450_000L, balance());
        assertEquals(19, catalog.getItems(ServiceType.FLIGHT).get(0).getStock());
    }

    @Test
    public void outOfStock_failsWithoutDebitOrOrder() {
        PayUtilityUseCase.Outcome outcome = useCase.execute(
                request("t1", item(ServiceType.HOTEL, "HT-NOVOTEL", 4)), POLICY);
        assertFalse(outcome.isSuccess());
        assertEquals(TransferFailure.OUT_OF_STOCK, outcome.getFailure());
        assertEquals(5_000_000L, balance());
        assertNull(orders.findByTxnId("t1"));
    }

    @Test
    public void movieTickets_recordSeatsInOrder() {
        PayUtilityUseCase.Outcome outcome = useCase.execute(
                request("t1", item(ServiceType.MOVIE, catalog.getItems(ServiceType.MOVIE).get(0).getId(), 2)), POLICY);
        assertTrue(outcome.isSuccess());
        assertEquals(190_000L, outcome.getOrder().getAmount());
        assertTrue(outcome.getOrder().getPayload().containsKey("seats"));
        assertEquals(5_000_000L - 190_000L, balance());
    }

    @Test
    public void ticketCodesAreUniqueAcrossPurchases() {
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 500_000_000L));
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 15; i++) {
            PayUtilityUseCase.Outcome outcome = useCase.execute(
                    request("t" + i, item(ServiceType.MOVIE, catalog.getItems(ServiceType.MOVIE).get(0).getId(), 1)), POLICY);
            assertTrue(outcome.isSuccess());
            assertTrue(codes.add(outcome.getOrder().getTicketCode()));
        }
        assertEquals(15, orders.findByOwner(OWNER).size());
    }

    @Test
    public void quoteComesFromProviderNotFromClient() {
        Quote quote = useCase.quote(item(ServiceType.HOTEL, "HT-MUONGTHANH", 1));
        assertEquals(1_350_000L, quote.getAmount());
        try {
            useCase.quote(item(ServiceType.HOTEL, "HT-NONE", 1));
            org.junit.Assert.fail("Mặt hàng lạ phải bị từ chối");
        } catch (ProviderException expected) {
            assertEquals(ProviderException.Reason.NOT_FOUND, expected.getReason());
        }
    }

    @Test
    public void catalogItemKeepsDetailsForDisplay() {
        CatalogItem flight = catalog.getItems(ServiceType.FLIGHT).get(0);
        assertEquals("SGN - HAN", flight.detail(CatalogItem.ROUTE));
        assertEquals("", flight.detail("missing"));
    }
}
