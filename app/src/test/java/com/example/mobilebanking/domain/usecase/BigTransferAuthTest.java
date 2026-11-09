package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.data.InMemoryTransferLedger;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.model.transaction.TransferRequest;
import com.example.mobilebanking.domain.model.transaction.TransferResult;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.transaction.TransactionService;
import com.example.mobilebanking.domain.usecase.transaction.TransferUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/**
 * Giao dịch lớn BẮT BUỘC quét mặt rồi Smart OTP (Khối 12 pha B vòng 2: không còn lối vân tay thay khuôn mặt): vượt
 * biometricPerTxn, hoặc tổng trong ngày vượt biometricDaily, hoặc thiết bị mới.
 */
public class BigTransferAuthTest {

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

    private TransferRequest request(String txnId, long amount, boolean otp, boolean face, boolean newDevice) {
        return new TransferRequest(txnId, "u1", "PHAM NGOC ANH", "3344345334", TO, amount, "", otp, face, newDevice);
    }

    @Test
    public void bigTransferWithFaceIsRecordedAsOtpFace() {
        TransferResult result = useCase.execute(request("t1", 15_000_000L, true, true, false), policy);
        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, result.getAuthMethod());
    }

    @Test
    public void bigTransferWithoutFaceIsRefused() {
        TransferResult result = useCase.execute(request("t2", 15_000_000L, true, false, false), policy);
        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.FACE_REQUIRED, result.getFailure());
    }

    @Test
    public void smallTransferNeedsOnlySmartOtp() {
        TransferResult result = useCase.execute(request("t3", 2_000_000L, true, false, false), policy);
        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.OTP, result.getAuthMethod());
    }

    @Test
    public void exactlyAtThresholdIsStillSmall() {
        TransferResult result = useCase.execute(
                request("t4", policy.getBiometricPerTxn(), true, false, false), policy);
        assertTrue(result.isSuccess());
        assertEquals(AuthMethod.OTP, result.getAuthMethod());
    }

    @Test
    public void faceNeverReplacesSmartOtp() {
        TransferResult result = useCase.execute(request("t5", 15_000_000L, false, true, false), policy);
        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.OTP_REQUIRED, result.getFailure());
    }

    @Test
    public void dailyTotalOverLimitRequiresFace() {
        // 9 + 9 = 18 triệu: chưa vượt 20 triệu/ngày, chỉ cần Smart OTP
        assertEquals(AuthMethod.OTP, useCase.execute(request("d1", 9_000_000L, true, false, false), policy).getAuthMethod());
        assertEquals(AuthMethod.OTP, useCase.execute(request("d2", 9_000_000L, true, false, false), policy).getAuthMethod());
        // 18 + 3 = 21 triệu: vượt, bắt buộc quét mặt
        TransferResult without = useCase.execute(request("d3", 3_000_000L, true, false, false), policy);
        assertEquals(TransferFailure.FACE_REQUIRED, without.getFailure());
        TransferResult with = useCase.execute(request("d4", 3_000_000L, true, true, false), policy);
        assertTrue(with.isSuccess());
        assertEquals(AuthMethod.OTP_FACE, with.getAuthMethod());
    }

    @Test
    public void newDeviceRequiresFaceEvenForSmallAmount() {
        TransferResult without = useCase.execute(request("n1", 1_000_000L, true, false, true), policy);
        assertEquals(TransferFailure.FACE_REQUIRED, without.getFailure());
    }
}
