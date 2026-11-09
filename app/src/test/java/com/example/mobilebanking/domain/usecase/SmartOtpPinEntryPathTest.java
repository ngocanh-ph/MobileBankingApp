package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.data.local.SmartOtpVerifier;
import com.example.mobilebanking.domain.model.customer.LoginResult;
import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.port.OtpCheck;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.example.mobilebanking.domain.rules.PinHasher;
import com.example.mobilebanking.domain.usecase.security.SmartOtpManager;
import com.example.mobilebanking.presentation.feature.auth.step.AuthStepHost;
import com.example.mobilebanking.presentation.feature.auth.step.OtpAttempts;

import org.junit.Before;
import org.junit.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Điều tra "nhập sai PIN không thấy ghi gì": chạy đúng đường đi của hai màn nhập PIN, từ lớp sát nút bấm nhất mà JUnit
 * dựng được, xuống SmartOtpManager THẬT, chỉ thay kho, Keystore và Firestore bằng bản giả (SmartOtpManagerTest).
 * <ul>
 *   <li>Xác nhận giao dịch: {@link OtpAttempts} + {@link SmartOtpVerifier}. TransferViewModel gọi đúng cặp này trong
 *       {@code onOtpEntered} nhưng không dựng được trong JUnit (LiveData cần Looper), nên test dừng ở cặp này.</li>
 * </ul>
 * Chứng minh: PIN sai tới ngưỡng thì trạng thái khóa được trả ra VÀ được ghi (cục bộ + AuthLockRepository.write).
 */
public class SmartOtpPinEntryPathTest {

    private static final String UID = "cus-0901234567";
    private static final String PIN = "246810";
    private static final String WRONG = "135792";
    private static final Instant T0 = Instant.parse("2026-10-26T03:00:00Z");
    private static final int MAX_ATTEMPTS = 3;
    private static final int LOCK_MINUTES = 15;

    private static final class MutableClock extends Clock {
        Instant now = T0;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final SmartOtpManagerTest.MemoryStore store = new SmartOtpManagerTest.MemoryStore();
    private final SmartOtpManagerTest.FlipVault vault = new SmartOtpManagerTest.FlipVault();
    private final SmartOtpManagerTest.FakeRemote remote = new SmartOtpManagerTest.FakeRemote();
    private final Fakes.FakeAudit audit = new Fakes.FakeAudit();
    private final MutableClock clock = new MutableClock();
    private SmartOtpManager manager;

    @Before
    public void setUp() {
        manager = new SmartOtpManager(store, vault, new PinHasher(1_000), remote,
                () -> new LockoutPolicy(MAX_ATTEMPTS, LOCK_MINUTES), audit, clock, new SecureRandom());
        assertTrue(manager.activate(UID, PIN));
    }

    // ---- Xác nhận giao dịch: OtpAttempts + SmartOtpVerifier (đúng cặp TransferViewModel.onOtpEntered gọi) ----

    @Test
    public void transfer_wrongPinsUpToTheThreshold_mapToWrongThenLockedAndWriteEachTime() {
        SmartOtpVerifier verifier = new SmartOtpVerifier(manager, () -> false);
        OtpAttempts attempts = new OtpAttempts();

        assertEquals(AuthStepHost.OtpOutcome.WRONG, attempts.enter(verifier, UID, WRONG));
        assertEquals(AuthStepHost.OtpOutcome.WRONG, attempts.enter(verifier, UID, WRONG));
        // Lần thứ ba chạm ngưỡng (3) của LockoutPolicy: khóa vừa kích hoạt nên luồng giao dịch phải hủy (TOO_MANY)
        assertEquals(AuthStepHost.OtpOutcome.TOO_MANY, attempts.enter(verifier, UID, WRONG));

        assertEquals(Duration.ofMinutes(LOCK_MINUTES), attempts.lockedFor());
        assertFalse(attempts.isAccountLocked());
        assertEquals(3, remote.writes.size());
        assertEquals(T0.plus(Duration.ofMinutes(LOCK_MINUTES)), remote.writes.get(2).getLockedUntil());
        // Đang khóa thì lần nhập tiếp theo không đếm thêm
        assertEquals(AuthStepHost.OtpOutcome.LOCKED, attempts.enter(verifier, UID, PIN));
        assertEquals(3, remote.writes.size());
    }

    @Test
    public void transfer_correctPinAfterFailures_resetsTheCounter() {
        SmartOtpVerifier verifier = new SmartOtpVerifier(manager, () -> false);
        OtpAttempts attempts = new OtpAttempts();
        attempts.enter(verifier, UID, WRONG);

        assertEquals(AuthStepHost.OtpOutcome.ACCEPTED, attempts.enter(verifier, UID, PIN));

        assertEquals(0, remote.writes.get(remote.writes.size() - 1).getFailedCount());
    }

    /** Ghi lại để loại trừ giả thuyết: mã cố định 123456 (công tắc debug) đi vòng qua LockoutPolicy, không ghi gì. */
    @Test
    public void transfer_fixedCodeSwitchOn_acceptsTheFixedCodeWithoutTouchingLockout() {
        SmartOtpVerifier verifier = new SmartOtpVerifier(manager, () -> true);
        OtpAttempts attempts = new OtpAttempts();

        assertEquals(AuthStepHost.OtpOutcome.ACCEPTED, attempts.enter(verifier, UID, "123456"));
        assertTrue(remote.writes.isEmpty());
        // Còn PIN sai khác 123456 vẫn được đếm bình thường dù công tắc bật
        assertEquals(AuthStepHost.OtpOutcome.WRONG, attempts.enter(verifier, UID, WRONG));
        assertEquals(1, remote.writes.size());
    }

    /** Ghi lại để loại trừ giả thuyết: chưa có Smart OTP trên máy này thì báo "chưa kích hoạt" và KHÔNG ghi gì cả. */
    @Test
    public void transfer_smartOtpNotActiveOnThisDevice_writesNothing() {
        store.clear(UID);
        SmartOtpVerifier verifier = new SmartOtpVerifier(manager, () -> false);
        OtpAttempts attempts = new OtpAttempts();

        assertEquals(AuthStepHost.OtpOutcome.LOCKED, attempts.enter(verifier, UID, WRONG));

        assertTrue(attempts.isNotActive());
        assertTrue(remote.writes.isEmpty());
    }
}
