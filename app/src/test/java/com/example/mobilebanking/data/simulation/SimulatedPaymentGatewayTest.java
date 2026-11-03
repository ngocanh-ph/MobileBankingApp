package com.example.mobilebanking.data.simulation;

import com.example.mobilebanking.data.banking.VnPaySigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.mobilebanking.domain.model.banking.GatewayResult;

import org.junit.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class SimulatedPaymentGatewayTest {

    // Khóa chỉ dùng trong test; app đọc khóa thật từ local.properties qua BuildConfig
    private static final String TMN = "TESTTMN1";
    private static final String SECRET = "unit-test-secret-not-used-in-app";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-17T03:00:00Z"), ZoneOffset.UTC);

    private final SimulatedPaymentGateway gateway = new SimulatedPaymentGateway(TMN, SECRET, CLOCK);
    private final SimulatedVnPayServer server = new SimulatedVnPayServer(TMN, SECRET);

    private static Map<String, String> rawReturn(String txnRef, long amountVnd, String responseCode) {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_Amount", Long.toString(amountVnd * 100));
        params.put("vnp_ResponseCode", responseCode);
        params.put("vnp_TransactionNo", "14123456");
        params.put("vnp_BankCode", "NCB");
        return params;
    }

    @Test
    public void validSignature_isAcceptedWithParsedFields() {
        Map<String, String> signed = server.signReturn(rawReturn("txn-1", 2_000_000L, "00"));
        GatewayResult result = gateway.verifyReturn(signed);
        assertTrue(result.isSignatureValid());
        assertTrue(result.isSuccess());
        assertEquals("txn-1", result.getTxnRef());
        assertEquals(2_000_000L, result.getAmount());
        assertEquals("14123456", result.getTransactionNo());
        assertEquals("NCB", result.getBankCode());
    }

    @Test
    public void signatureIsHmacSha512OverSortedUrlEncodedParams() throws Exception {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_TxnRef", "abc 1");
        params.put("vnp_Amount", "100");
        params.put("vnp_Empty", "");
        params.put("other", "ignored");
        params.put("vnp_SecureHash", "ignored");
        String expectedData = "vnp_Amount=100&vnp_TxnRef=abc+1";
        assertEquals(expectedData, VnPaySigner.hashData(params));

        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        StringBuilder hex = new StringBuilder();
        for (byte b : mac.doFinal(expectedData.getBytes(StandardCharsets.UTF_8))) {
            hex.append(String.format("%02x", b));
        }
        assertEquals(hex.toString(), VnPaySigner.sign(SECRET, params));
        assertEquals(128, hex.length()); // SHA-512 = 64 byte = 128 ký tự hex
    }

    @Test
    public void wrongSignature_isRejected() {
        Map<String, String> signed = new HashMap<>(server.signReturn(rawReturn("txn-1", 2_000_000L, "00")));
        String hash = signed.get("vnp_SecureHash");
        char last = hash.charAt(hash.length() - 1);
        signed.put("vnp_SecureHash", hash.substring(0, hash.length() - 1) + (last == 'a' ? 'b' : 'a'));
        GatewayResult result = gateway.verifyReturn(signed);
        assertFalse(result.isSignatureValid());
        assertFalse(result.isSuccess());
        assertNull(result.getTxnRef());
        assertEquals(0L, result.getAmount());
    }

    @Test
    public void missingOrEmptySignature_isRejected() {
        Map<String, String> signed = new HashMap<>(server.signReturn(rawReturn("txn-1", 2_000_000L, "00")));
        signed.remove("vnp_SecureHash");
        assertFalse(gateway.verifyReturn(signed).isSignatureValid());
        signed.put("vnp_SecureHash", "");
        assertFalse(gateway.verifyReturn(signed).isSignatureValid());
    }

    @Test
    public void amountTamperedAfterSigning_isRejected() {
        Map<String, String> signed = new HashMap<>(server.signReturn(rawReturn("txn-1", 10_000L, "00")));
        signed.put("vnp_Amount", Long.toString(50_000_000L * 100)); // sửa 10.000 thành 50.000.000
        assertFalse(gateway.verifyReturn(signed).isSignatureValid());
    }

    @Test
    public void txnRefOrResponseCodeTampered_isRejected() {
        Map<String, String> signed = new HashMap<>(server.signReturn(rawReturn("txn-1", 10_000L, "24")));
        signed.put("vnp_ResponseCode", "00"); // đổi "khách hủy" thành "thành công"
        assertFalse(gateway.verifyReturn(signed).isSignatureValid());
        Map<String, String> other = new HashMap<>(server.signReturn(rawReturn("txn-1", 10_000L, "00")));
        other.put("vnp_TxnRef", "txn-2");
        assertFalse(gateway.verifyReturn(other).isSignatureValid());
    }

    @Test
    public void signedWithAnotherSecret_isRejected() {
        SimulatedVnPayServer attacker = new SimulatedVnPayServer(TMN, "attacker-guess");
        Map<String, String> forged = attacker.signReturn(rawReturn("txn-1", 2_000_000L, "00"));
        assertFalse(gateway.verifyReturn(forged).isSignatureValid());
    }

    @Test
    public void differentTmnCode_isRejectedEvenWithValidSignatureForThatCode() {
        SimulatedVnPayServer otherMerchant = new SimulatedVnPayServer("OTHERTMN", SECRET);
        assertFalse(gateway.verifyReturn(otherMerchant.signReturn(rawReturn("txn-1", 10_000L, "00")))
                .isSignatureValid());
    }

    @Test
    public void declinedPayment_hasValidSignatureButIsNotSuccess() {
        GatewayResult result = gateway.verifyReturn(server.signReturn(rawReturn("txn-1", 10_000L, "24")));
        assertTrue(result.isSignatureValid());
        assertFalse(result.isSuccess());
        assertEquals("24", result.getResponseCode());
    }

    @Test
    public void createPaymentUrl_carriesAmountTimesHundredTxnRefAndSignature() throws Exception {
        String url = gateway.createPaymentUrl(2_000_000L, "txn-1");
        assertTrue(url.startsWith(SimulatedPaymentGateway.PAYMENT_PAGE + "?"));
        Map<String, String> query = new TreeMap<>();
        for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
            String[] kv = pair.split("=", 2);
            query.put(kv[0], URLDecoder.decode(kv[1], "US-ASCII"));
        }
        assertEquals("200000000", query.get("vnp_Amount"));
        assertEquals("txn-1", query.get("vnp_TxnRef"));
        assertEquals(TMN, query.get("vnp_TmnCode"));
        assertEquals(SimulatedPaymentGateway.RETURN_URL, query.get("vnp_ReturnUrl"));
        assertEquals("20261017100000", query.get("vnp_CreateDate"));
        assertEquals(VnPaySigner.sign(SECRET, query), query.get("vnp_SecureHash"));
        // URL không chứa khóa bí mật
        assertFalse(url.contains(SECRET));
    }

    @Test
    public void unconfiguredKeys_failClearly() {
        SimulatedPaymentGateway blank = new SimulatedPaymentGateway("", "", CLOCK);
        try {
            blank.createPaymentUrl(10_000L, "txn-1");
            fail("Thiếu khóa phải báo lỗi cấu hình");
        } catch (IllegalStateException expected) {
            // đúng
        }
        try {
            blank.verifyReturn(new HashMap<String, String>());
            fail("Thiếu khóa phải báo lỗi cấu hình");
        } catch (IllegalStateException expected) {
            // đúng
        }
        try {
            new SimulatedVnPayServer("", "").signReturn(new HashMap<String, String>());
            fail("Thiếu khóa phải báo lỗi cấu hình");
        } catch (IllegalStateException expected) {
            // đúng
        }
    }
}
