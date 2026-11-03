package com.example.mobilebanking.domain.usecase.banking;

import com.example.mobilebanking.domain.model.banking.Notification;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.testing.InMemoryTransferLedger;
import com.example.mobilebanking.data.simulation.SimulatedPaymentGateway;
import com.example.mobilebanking.data.simulation.SimulatedVnPayServer;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.rules.banking.TransferLimitRule;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

public class GatewayDepositUseCaseTest {

    private static final String TMN = "TESTTMN1";
    private static final String SECRET = "unit-test-secret-not-used-in-app";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-17T03:00:00Z"), ZoneOffset.UTC);
    private static final String OWNER = "cus-0901234567";
    private static final String ACCOUNT = "3344345334";

    private InMemoryTransferLedger ledger;
    private SimulatedVnPayServer server;
    private GatewayDepositUseCase useCase;

    @Before
    public void setUp() {
        ledger = new InMemoryTransferLedger();
        ledger.saveAccount(Account.checking(ACCOUNT, OWNER, "Thanh toán chính", 4_055_000L));
        server = new SimulatedVnPayServer(TMN, SECRET);
        TransactionService service = new TransactionService(ledger, CLOCK,
                new TransferLimitRule(Policy.simulatedDefault()));
        useCase = new GatewayDepositUseCase(new SimulatedPaymentGateway(TMN, SECRET, CLOCK), service, ledger);
    }

    private static Map<String, String> raw(String txnRef, long amountVnd, String code) {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_Amount", Long.toString(amountVnd * 100));
        params.put("vnp_ResponseCode", code);
        params.put("vnp_TransactionNo", "14123456");
        params.put("vnp_BankCode", "NCB");
        return params;
    }

    private GatewayDepositUseCase.Pending start(long amount) {
        GatewayDepositUseCase.StartResult result = useCase.start(OWNER, ACCOUNT, amount);
        assertNull(result.getError());
        assertTrue(useCase.authorize(result.getPending().getTxnId(), AuthMethod.OTP));
        return result.getPending();
    }

    private long balance() {
        return ledger.findAccount(ACCOUNT).getBalance();
    }

    @Test
    public void validReturn_creditsAccountWithDepositTransactionWithoutSourceAccount() {
        GatewayDepositUseCase.Pending pending = start(2_000_000L);
        assertTrue(pending.getPaymentUrl().contains("vnp_TxnRef=" + pending.getTxnId()));

        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER,
                server.signReturn(raw(pending.getTxnId(), 2_000_000L, "00")));
        assertTrue(outcome.isSuccess());
        assertEquals(4_055_000L + 2_000_000L, balance());

        Transaction deposit = outcome.getTransaction();
        assertEquals(Transaction.Type.DEPOSIT, deposit.getType());
        assertEquals(Transaction.Direction.IN, deposit.getDirection());
        assertEquals(Transaction.Status.SUCCESS, deposit.getStatus());
        assertNull(deposit.getFromBalanceAfter()); // fromAccount null: tiền đến từ ngoài hệ thống
        assertEquals(Long.valueOf(6_055_000L), deposit.getToBalanceAfter());
        assertEquals(AuthMethod.OTP, deposit.getAuthMethod());
        assertEquals("Nạp tiền qua VNPay", deposit.getDescription());
        assertNotNull(deposit.getRefCode());
        assertEquals(1, ledger.getNotifications(OWNER).size());
        assertEquals(com.example.mobilebanking.domain.model.banking.Notification.Type.DEPOSIT_RECEIVED,
                ledger.getNotifications(OWNER).get(0).getType());
    }

    @Test
    public void notAuthorizedByOtp_creditsNothingEvenWhenGatewayReportsSuccess() {
        GatewayDepositUseCase.Pending pending = useCase.start(OWNER, ACCOUNT, 2_000_000L).getPending();
        assertNull(pending.getAuthMethod());
        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER,
                server.signReturn(raw(pending.getTxnId(), 2_000_000L, "00")));
        assertEquals(GatewayDepositUseCase.Error.AUTH_REQUIRED, outcome.getError());
        assertEquals(4_055_000L, balance());
    }

    @Test
    public void authorizeRecordsFaceMethodAndRejectsOtherMethods() {
        GatewayDepositUseCase.Pending pending = useCase.start(OWNER, ACCOUNT, 20_000_000L).getPending();
        assertFalse(useCase.authorize(pending.getTxnId(), AuthMethod.GATEWAY));
        assertFalse(useCase.authorize(pending.getTxnId(), AuthMethod.OFFICER));
        assertFalse(useCase.authorize("khong-co", AuthMethod.OTP));
        assertTrue(useCase.authorize(pending.getTxnId(), AuthMethod.OTP_FACE));
        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER,
                server.signReturn(raw(pending.getTxnId(), 20_000_000L, "00")));
        assertTrue(outcome.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, outcome.getTransaction().getAuthMethod());
    }

    @Test
    public void wrongSignature_creditsNothing() {
        GatewayDepositUseCase.Pending pending = start(2_000_000L);
        Map<String, String> forged = new HashMap<>(server.signReturn(raw(pending.getTxnId(), 2_000_000L, "00")));
        forged.put("vnp_SecureHash", "0".repeat(128));
        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER, forged);
        assertEquals(GatewayDepositUseCase.Error.SIGNATURE_INVALID, outcome.getError());
        assertEquals(4_055_000L, balance());
        assertTrue(ledger.getTransactions().isEmpty());
    }

    @Test
    public void amountTamperedAfterSigning_creditsNothing() {
        GatewayDepositUseCase.Pending pending = start(10_000L);
        Map<String, String> tampered = new HashMap<>(server.signReturn(raw(pending.getTxnId(), 10_000L, "00")));
        tampered.put("vnp_Amount", Long.toString(50_000_000L * 100));
        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER, tampered);
        assertEquals(GatewayDepositUseCase.Error.SIGNATURE_INVALID, outcome.getError());
        assertEquals(4_055_000L, balance());
    }

    @Test
    public void validSignatureButDifferentAmountFromPending_creditsNothing() {
        GatewayDepositUseCase.Pending pending = start(10_000L);
        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER,
                server.signReturn(raw(pending.getTxnId(), 5_000_000L, "00")));
        assertEquals(GatewayDepositUseCase.Error.MISMATCH, outcome.getError());
        assertEquals(4_055_000L, balance());
    }

    @Test
    public void unknownTxnRef_creditsNothing() {
        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER,
                server.signReturn(raw("never-started", 2_000_000L, "00")));
        assertEquals(GatewayDepositUseCase.Error.UNKNOWN_TRANSACTION, outcome.getError());
        assertEquals(4_055_000L, balance());
    }

    @Test
    public void declinedByGateway_creditsNothing() {
        GatewayDepositUseCase.Pending pending = start(2_000_000L);
        GatewayDepositUseCase.Outcome outcome = useCase.complete(OWNER,
                server.signReturn(raw(pending.getTxnId(), 2_000_000L, "24")));
        assertEquals(GatewayDepositUseCase.Error.PAYMENT_DECLINED, outcome.getError());
        assertEquals(4_055_000L, balance());
    }

    @Test
    public void sameReturnProcessedTwice_creditsOnlyOnce() {
        GatewayDepositUseCase.Pending pending = start(2_000_000L);
        Map<String, String> signed = server.signReturn(raw(pending.getTxnId(), 2_000_000L, "00"));
        GatewayDepositUseCase.Outcome first = useCase.complete(OWNER, signed);
        GatewayDepositUseCase.Outcome second = useCase.complete(OWNER, signed);
        assertTrue(first.isSuccess());
        assertTrue(second.isSuccess());
        assertEquals(4_055_000L + 2_000_000L, balance());
        assertEquals(1, ledger.getTransactions().size());
        assertEquals(1, ledger.getNotifications(OWNER).size());
    }

    @Test
    public void anotherUsersSession_cannotCompleteMyDeposit() {
        GatewayDepositUseCase.Pending pending = start(2_000_000L);
        GatewayDepositUseCase.Outcome outcome = useCase.complete("cus-other",
                server.signReturn(raw(pending.getTxnId(), 2_000_000L, "00")));
        assertEquals(GatewayDepositUseCase.Error.MISMATCH, outcome.getError());
        assertEquals(4_055_000L, balance());
    }

    @Test
    public void start_validatesAmountRangeAndAccount() {
        assertEquals(GatewayDepositUseCase.Error.INVALID_AMOUNT, useCase.start(OWNER, ACCOUNT, 9_999L).getError());
        assertEquals(GatewayDepositUseCase.Error.INVALID_AMOUNT,
                useCase.start(OWNER, ACCOUNT, 50_000_001L).getError());
        assertNull(useCase.start(OWNER, ACCOUNT, 10_000L).getError());
        assertNull(useCase.start(OWNER, ACCOUNT, 50_000_000L).getError());
        assertEquals(GatewayDepositUseCase.Error.ACCOUNT_INVALID, useCase.start("cus-other", ACCOUNT, 100_000L).getError());
        assertEquals(GatewayDepositUseCase.Error.ACCOUNT_INVALID, useCase.start(OWNER, "9999999999", 100_000L).getError());
    }

    @Test
    public void savingAccountCannotBeToppedUp() {
        ledger.saveAccount(Account.saving("5566001122", OWNER, "Tiết kiệm", 50_000_000L, 5.2, 6,
                LocalDate.of(2027, 4, 17)));
        assertEquals(GatewayDepositUseCase.Error.ACCOUNT_INVALID,
                useCase.start(OWNER, "5566001122", 100_000L).getError());
    }

    @Test
    public void missingKeys_reportNotConfiguredAndNeverCredit() {
        TransactionService service = new TransactionService(ledger, CLOCK,
                new TransferLimitRule(Policy.simulatedDefault()));
        GatewayDepositUseCase unconfigured = new GatewayDepositUseCase(new SimulatedPaymentGateway("", "", CLOCK),
                service, ledger);
        assertEquals(GatewayDepositUseCase.Error.NOT_CONFIGURED,
                unconfigured.start(OWNER, ACCOUNT, 100_000L).getError());
        assertFalse(unconfigured.complete(OWNER, new HashMap<String, String>()).isSuccess());
        assertEquals(4_055_000L, balance());
    }
}
