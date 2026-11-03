package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.simulation.SimulatedVnPayServer;
import com.example.mobilebanking.data.simulation.SimulatedPaymentGateway;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.testing.InMemoryTransferLedger;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.model.banking.DeclineReason;
import com.example.mobilebanking.domain.model.banking.GatewayResult;
import com.example.mobilebanking.domain.rules.banking.TransferLimitRule;
import com.example.mobilebanking.domain.usecase.banking.GatewayDepositUseCase;
import com.example.mobilebanking.domain.usecase.banking.TransactionService;

import org.junit.Test;

import java.net.URLDecoder;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public class VnPaySandboxGatewayTest {

    // Khóa chỉ dùng trong test; app đọc khóa thật từ local.properties qua BuildConfig
    private static final String TMN = "TESTTMN1";
    private static final String SECRET = "unit-test-secret-not-used-in-app";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-17T03:00:00Z"), ZoneOffset.UTC);
    // HMAC SHA512 tính độc lập (Python hmac) trên chuỗi đã sắp xếp của kết quả thành công 10.000 VND, txn-1
    private static final String VECTOR_HASH = "df9df3d4227bd75288c987f0249a0f959c4ded50fde1a5db54b4d6d3e800fff2"
            + "2ebe11f6c18fe61aec92483327984ab3c77fdd3abf8ba64470a5b237f3c2b4f9";

    private final VnPaySandboxGateway gateway = new VnPaySandboxGateway(TMN, SECRET, CLOCK);

    /** Kết quả như VNPay trả về return URL, tự ký bằng cùng khóa. */
    private static Map<String, String> vnpayReturn(String txnRef, long amountVnd, String code, String status) {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_TmnCode", TMN);
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_Amount", Long.toString(amountVnd * 100));
        params.put("vnp_ResponseCode", code);
        params.put("vnp_TransactionStatus", status);
        params.put("vnp_TransactionNo", "14123456");
        params.put("vnp_BankCode", "NCB");
        params.put("vnp_SecureHashType", "HmacSHA512");
        params.put("vnp_SecureHash", VnPaySigner.sign(SECRET, params));
        return params;
    }

    @Test
    public void signature_matchesIndependentlyComputedVector() {
        Map<String, String> params = vnpayReturn("txn-1", 10_000L, "00", "00");
        assertEquals(VECTOR_HASH, params.get("vnp_SecureHash"));
        assertTrue(gateway.verifyReturn(params).isSuccess());
    }

    @Test
    public void secureHashTypeIsExcludedFromSignedString() {
        Map<String, String> params = vnpayReturn("txn-1", 10_000L, "00", "00");
        params.remove("vnp_SecureHashType");
        assertTrue(gateway.verifyReturn(params).isSignatureValid());
    }

    @Test
    public void wrongSignature_isRejected() {
        Map<String, String> params = vnpayReturn("txn-1", 10_000L, "00", "00");
        params.put("vnp_SecureHash", "0" + params.get("vnp_SecureHash").substring(1));
        GatewayResult result = gateway.verifyReturn(params);
        assertFalse(result.isSignatureValid());
        assertFalse(result.isSuccess());
    }

    @Test
    public void unsignedReturn_isRejected() {
        Map<String, String> params = vnpayReturn("txn-1", 10_000L, "00", "00");
        params.remove("vnp_SecureHash");
        assertFalse(gateway.verifyReturn(params).isSignatureValid());
    }

    @Test
    public void tamperedAmountOrOtherTmnCode_isRejected() {
        Map<String, String> tampered = vnpayReturn("txn-1", 10_000L, "00", "00");
        tampered.put("vnp_Amount", "5000000000");
        assertFalse(gateway.verifyReturn(tampered).isSignatureValid());

        Map<String, String> other = new HashMap<>(vnpayReturn("txn-1", 10_000L, "00", "00"));
        other.put("vnp_TmnCode", "OTHERTMN");
        other.put("vnp_SecureHash", VnPaySigner.sign(SECRET, other));
        assertFalse(gateway.verifyReturn(other).isSignatureValid());
    }

    @Test
    public void responseCode00ButTransactionStatusNot00_isNotSuccess() {
        GatewayResult failed = gateway.verifyReturn(vnpayReturn("txn-1", 10_000L, "00", "02"));
        assertTrue(failed.isSignatureValid());
        assertFalse(failed.isSuccess());

        Map<String, String> missing = new HashMap<>(vnpayReturn("txn-1", 10_000L, "00", "00"));
        missing.remove("vnp_TransactionStatus");
        missing.put("vnp_SecureHash", VnPaySigner.sign(SECRET, missing));
        assertFalse(gateway.verifyReturn(missing).isSuccess());
    }

    @Test
    public void createPaymentUrl_followsVnpayDocAndSignsSortedParams() throws Exception {
        String url = gateway.createPaymentUrl(2_000_000L, "txn-1");
        assertTrue(url.startsWith(VnPaySandboxGateway.PAYMENT_ENDPOINT + "?"));
        Map<String, String> query = new TreeMap<>();
        for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
            String[] kv = pair.split("=", 2);
            query.put(kv[0], URLDecoder.decode(kv[1], "US-ASCII"));
        }
        assertEquals("200000000", query.get("vnp_Amount"));
        assertEquals("txn-1", query.get("vnp_TxnRef"));
        assertEquals(TMN, query.get("vnp_TmnCode"));
        assertEquals("pay", query.get("vnp_Command"));
        assertEquals("VND", query.get("vnp_CurrCode"));
        assertEquals("vn", query.get("vnp_Locale"));
        assertEquals(VnPaySandboxGateway.RETURN_URL, query.get("vnp_ReturnUrl"));
        assertEquals("20261017100000", query.get("vnp_CreateDate"));
        assertEquals("20261017101500", query.get("vnp_ExpireDate"));
        assertEquals(VnPaySigner.sign(SECRET, query), query.get("vnp_SecureHash"));
        assertTrue(url.indexOf("vnp_Amount=") < url.indexOf("vnp_Command="));
        assertFalse(url.contains(SECRET));
    }

    @Test
    public void unconfiguredKeys_failClearly() {
        VnPaySandboxGateway blank = new VnPaySandboxGateway("", "", CLOCK);
        assertFalse(blank.isConfigured());
        try {
            blank.createPaymentUrl(10_000L, "txn-1");
            fail("Thiếu khóa phải báo lỗi cấu hình");
        } catch (IllegalStateException expected) {
            // đúng
        }
    }

    @Test
    public void responseCodes_mapToVietnameseReasons() {
        assertEquals(DeclineReason.CANCELLED, DeclineReason.fromCode("24"));
        assertEquals(DeclineReason.INSUFFICIENT_FUNDS, DeclineReason.fromCode("51"));
        assertEquals(DeclineReason.LIMIT_EXCEEDED, DeclineReason.fromCode("65"));
        assertEquals(DeclineReason.EXPIRED, DeclineReason.fromCode("11"));
        assertEquals(DeclineReason.WRONG_OTP, DeclineReason.fromCode("13"));
        assertEquals(DeclineReason.AUTH_FAILED, DeclineReason.fromCode("79"));
        assertEquals(DeclineReason.BANK_MAINTENANCE, DeclineReason.fromCode("75"));
        assertEquals(DeclineReason.OTHER, DeclineReason.fromCode("99"));
        assertEquals(DeclineReason.OTHER, DeclineReason.fromCode(null));
    }

    @Test
    public void fallbackGateway_usesSandboxOnlyWhenEnabledConfiguredAndOnline() {
        SimulatedPaymentGateway mock = new SimulatedPaymentGateway(TMN, SECRET, CLOCK);
        SimulatedVnPayServer server = new SimulatedVnPayServer(TMN, SECRET);
        assertTrue(new FallbackPaymentGateway(gateway, mock, server, true, () -> true)
                .createPaymentUrl(10_000L, "a").startsWith(VnPaySandboxGateway.PAYMENT_ENDPOINT));
        assertTrue(new FallbackPaymentGateway(gateway, mock, server, true, () -> false)
                .createPaymentUrl(10_000L, "a").startsWith(SimulatedPaymentGateway.PAYMENT_PAGE));
        assertTrue(new FallbackPaymentGateway(gateway, mock, server, false, () -> true)
                .createPaymentUrl(10_000L, "a").startsWith(SimulatedPaymentGateway.PAYMENT_PAGE));
        VnPaySandboxGateway noKeys = new VnPaySandboxGateway("", "", CLOCK);
        assertTrue(new FallbackPaymentGateway(noKeys, mock, server, true, () -> true)
                .createPaymentUrl(10_000L, "a").startsWith(SimulatedPaymentGateway.PAYMENT_PAGE));
    }

    @Test
    public void fallbackGateway_neverSignsSandboxReturnsForTheApp() {
        FallbackPaymentGateway fallback = new FallbackPaymentGateway(gateway,
                new SimulatedPaymentGateway(TMN, SECRET, CLOCK), new SimulatedVnPayServer(TMN, SECRET), true, () -> true);
        fallback.createPaymentUrl(10_000L, "txn-1");
        Map<String, String> unsigned = new HashMap<>();
        unsigned.put("vnp_TxnRef", "txn-1");
        unsigned.put("vnp_Amount", "1000000");
        unsigned.put("vnp_ResponseCode", "00");
        unsigned.put("vnp_TransactionStatus", "00");
        assertSame(unsigned, fallback.signReturn(unsigned));
        assertFalse(fallback.verifyReturn(fallback.signReturn(unsigned)).isSignatureValid());
    }

    @Test
    public void sameTxnRefReturnedTwice_creditsOnlyOnce() {
        InMemoryTransferLedger ledger = new InMemoryTransferLedger();
        ledger.saveAccount(Account.checking("3344345334", "cus-1", "Thanh toán chính", 1_000_000L));
        TransactionService service = new TransactionService(ledger, CLOCK,
                new TransferLimitRule(Policy.simulatedDefault()));
        FallbackPaymentGateway fallback = new FallbackPaymentGateway(gateway,
                new SimulatedPaymentGateway(TMN, SECRET, CLOCK), new SimulatedVnPayServer(TMN, SECRET), true, () -> true);
        GatewayDepositUseCase useCase = new GatewayDepositUseCase(fallback, service, ledger);

        GatewayDepositUseCase.Pending pending = useCase.start("cus-1", "3344345334", 2_000_000L).getPending();
        useCase.authorize(pending.getTxnId(), com.example.mobilebanking.domain.model.identity.AuthMethod.OTP);
        Map<String, String> result = vnpayReturn(pending.getTxnId(), 2_000_000L, "00", "00");
        assertTrue(useCase.complete("cus-1", fallback.signReturn(result)).isSuccess());
        assertTrue(useCase.complete("cus-1", fallback.signReturn(result)).isSuccess());
        assertEquals(3_000_000L, ledger.findAccount("3344345334").getBalance());

        // Số tiền lệch với lúc khởi tạo thì không cộng dù chữ ký đúng
        GatewayDepositUseCase.Pending other = useCase.start("cus-1", "3344345334", 2_000_000L).getPending();
        GatewayDepositUseCase.Outcome mismatch = useCase.complete("cus-1",
                fallback.signReturn(vnpayReturn(other.getTxnId(), 50_000_000L, "00", "00")));
        assertEquals(GatewayDepositUseCase.Error.MISMATCH, mismatch.getError());
        assertNull(mismatch.getTransaction());
        assertEquals(3_000_000L, ledger.findAccount("3344345334").getBalance());

        // Khách hủy (24): không cộng, kèm lý do
        GatewayDepositUseCase.Outcome cancelled = useCase.complete("cus-1",
                fallback.signReturn(vnpayReturn(other.getTxnId(), 2_000_000L, "24", "02")));
        assertEquals(GatewayDepositUseCase.Error.PAYMENT_DECLINED, cancelled.getError());
        assertEquals(DeclineReason.CANCELLED, cancelled.getDeclineReason());
        assertEquals(3_000_000L, ledger.findAccount("3344345334").getBalance());
    }
}
