package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.data.InMemoryTransferLedger;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AuthMethod;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.model.TransferFailure;
import com.example.mobilebanking.domain.model.TransferRequest;
import com.example.mobilebanking.domain.model.TransferResult;
import com.example.mobilebanking.domain.rules.TransferLimitRule;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/** Vân tay thay khuôn mặt khi BiometricRule yêu cầu sinh trắc (#57): ghi OTP_FINGERPRINT, không thay thế được Smart OTP. */
public class FingerprintAuthMethodTest {

    private static final class TestLedger extends InMemoryTransferLedger {
        void addAccount(Account account) {
            seedAccount(account);
        }
    }

    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z");
    private static final Recipient TO = new Recipient("MAV", "MAV Bank", "1122334455", "Trần Minh Khoa");
    private final Policy policy = Policy.simulatedDefault();
    private TransferUseCase useCase;

    @Before
    public void setUp() {
        TestLedger ledger = new TestLedger();
        ledger.addAccount(Account.checking("3344345334", "u1", "Thanh toán", 150_000_000L));
        ledger.addAccount(Account.checking("1122334455", "u2", "Thanh toán", 8_000_000L));
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        useCase = new TransferUseCase(ledger, new TransactionService(ledger, clock, new TransferLimitRule(policy)),
                clock, () -> false);
    }

    private TransferRequest request(String txnId, long amount, boolean otp, boolean biometric, boolean fingerprint) {
        return new TransferRequest(txnId, "u1", "PHAM NGOC ANH", "3344345334", TO, amount, "", otp, biometric, false)
                .withFingerprint(fingerprint);
    }

    @Test
    public void bigTransferWithFingerprintIsRecordedAsOtpFingerprint() {
        TransferResult result = useCase.execute(request("t1", 15_000_000L, true, true, true), policy);
        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.OTP_FINGERPRINT, result.getAuthMethod());
    }

    @Test
    public void bigTransferWithFaceIsStillOtpFace() {
        TransferResult result = useCase.execute(request("t2", 15_000_000L, true, true, false), policy);
        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, result.getAuthMethod());
    }

    @Test
    public void smallTransferNeedsOnlySmartOtp() {
        TransferResult result = useCase.execute(request("t3", 2_000_000L, true, false, false), policy);
        assertEquals(AuthMethod.OTP, result.getAuthMethod());
    }

    @Test
    public void aFingerprintFlagWithoutAPassedBiometricStepDoesNotSatisfyTheRule() {
        TransferResult result = useCase.execute(request("t4", 15_000_000L, true, false, true), policy);
        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.FACE_REQUIRED, result.getFailure());
    }

    @Test
    public void fingerprintNeverReplacesSmartOtp() {
        TransferResult result = useCase.execute(request("t5", 15_000_000L, false, true, true), policy);
        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.OTP_REQUIRED, result.getFailure());
    }
}
