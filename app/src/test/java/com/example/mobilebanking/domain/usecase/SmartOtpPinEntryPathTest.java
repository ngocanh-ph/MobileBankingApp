package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.data.SmartOtpVerifier;
import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.example.mobilebanking.domain.rules.PinHasher;
import com.example.mobilebanking.domain.security.OtpCheck;
import com.example.mobilebanking.feature.authstep.AuthStepHost;
import com.example.mobilebanking.feature.authstep.OtpAttempts;
import com.example.mobilebanking.feature.settings.SmartOtpManageViewModel;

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
 *   <li>Quản lý Smart OTP: {@link SmartOtpManageViewModel#unlockWithPin} (ViewModel thật).</li>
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

    /** Chỉ getCurrentUser được ViewModel dùng ở constructor; các hàm LiveData không chạy trong test. */
    private static final class FakeAuth implements AuthRepository {
        @NonNull @Override public LiveData<Resource<LoginResult>> login(@NonNull String l, @NonNull String p) { return null; }
        @NonNull @Override public LiveData<Resource<Boolean>> requestPasswordReset(@NonNull String p) { return null; }
        @NonNull @Override public LiveData<Resource<Boolean>> requestDeviceOtp(@NonNull String u) { return null; }
        @NonNull @Override public LiveData<Resource<LoginResult>> verifyDeviceOtp(@NonNull String u, @NonNull String o) { return null; }
        @NonNull @Override public LiveData<Resource<LoginResult>> verifyDeviceBiometric(@NonNull String u) { return null; }
        @NonNull @Override public LiveData<Resource<Boolean>> setupSmartOtp(@NonNull String u, @NonNull String p) { return null; }
        @NonNull @Override public LiveData<Resource<LoginResult>> loginWithBiometric(@NonNull String l) { return null; }
        @Override public void completeLogin(@NonNull String u) { }
        @Override public void logout() { }

        @Nullable
        @Override
        public User getCurrentUser() {
            return new User(UID, "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER, "0012345");
        }
    }

    private final SmartOtpManagerTest.MemoryStore store = new SmartOtpManagerTest.MemoryStore();
    private final SmartOtpManagerTest.FlipVault vault = new SmartOtpManagerTest.FlipVault();
    private final SmartOtpManagerTest.FakeRemote remote = new SmartOtpManagerTest.FakeRemote();
    private final Fakes.FakeAudit audit = new Fakes.FakeAudit();
    private final MutableClock clock = new MutableClock();
    private SmartOtpManager manager;
    private SmartOtpManageViewModel manageViewModel;

    @Before
    public void setUp() {
        manager = new SmartOtpManager(store, vault, new PinHasher(1_000), remote,
                () -> new LockoutPolicy(MAX_ATTEMPTS, LOCK_MINUTES), audit, clock, new SecureRandom());
        assertTrue(manager.activate(UID, PIN));
        // preferences, credentials, devices không được unlockWithPin đụng tới nên truyền null
        manageViewModel = new SmartOtpManageViewModel(new FakeAuth(), manager, null, null, null);
    }

    // ---- Màn Quản lý Smart OTP: SmartOtpManageViewModel.unlockWithPin ----

    @Test
    public void manage_wrongPin_isCountedAndWrittenToTheServerEveryTime() {
        OtpCheck first = manageViewModel.unlockWithPin(WRONG);

        assertEquals(OtpCheck.Status.WRONG, first.getStatus());
        assertEquals(MAX_ATTEMPTS - 1, first.getAttemptsLeft());
        assertEquals(1, remote.writes.size());
        assertEquals(1, remote.writes.get(0).getFailedCount());
        assertNull(remote.writes.get(0).getLockedUntil());
        assertEquals(1, store.getLockout(UID).getFailedCount());
        assertFalse(manageViewModel.isUnlocked());
    }

    @Test
    public void manage_wrongPinsUpToTheThreshold_returnLockedStateAndWriteLockedUntil() {
        assertEquals(OtpCheck.Status.WRONG, manageViewModel.unlockWithPin(WRONG).getStatus());
        assertEquals(OtpCheck.Status.WRONG, manageViewModel.unlockWithPin(WRONG).getStatus());
        OtpCheck third = manageViewModel.unlockWithPin(WRONG);

        assertEquals(OtpCheck.Status.LOCKED, third.getStatus());
        assertEquals(Duration.ofMinutes(LOCK_MINUTES), third.getLockedFor());
        // Mỗi lần sai tăng đúng 1 như Rules v3 yêu cầu, lần thứ ba kèm lockedUntil
        assertEquals(3, remote.writes.size());
        assertEquals(1, remote.writes.get(0).getFailedCount());
        assertEquals(2, remote.writes.get(1).getFailedCount());
        assertEquals(3, remote.writes.get(2).getFailedCount());
        assertEquals(T0.plus(Duration.ofMinutes(LOCK_MINUTES)), remote.writes.get(2).getLockedUntil());
        assertFalse(manageViewModel.isUnlocked());
    }

    @Test
    public void manage_whileLocked_evenTheCorrectPinIsRefusedAndNothingMoreIsWritten() {
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            manageViewModel.unlockWithPin(WRONG);
        }
        int writes = remote.writes.size();

        OtpCheck correctWhileLocked = manageViewModel.unlockWithPin(PIN);

        assertEquals(OtpCheck.Status.LOCKED, correctWhileLocked.getStatus());
        assertFalse(manageViewModel.isUnlocked());
        assertEquals(writes, remote.writes.size());
    }

    @Test
    public void manage_afterTheLockExpires_correctPinUnlocksAndResetsTheServerCounter() {
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            manageViewModel.unlockWithPin(WRONG);
        }
        clock.now = T0.plus(Duration.ofMinutes(LOCK_MINUTES)).plusSeconds(1);

        OtpCheck check = manageViewModel.unlockWithPin(PIN);

        assertTrue(check.isOk());
        assertTrue(manageViewModel.isUnlocked());
        LockoutPolicy.State last = remote.writes.get(remote.writes.size() - 1);
        assertEquals(0, last.getFailedCount());
        assertNull(last.getLockedUntil());
    }

    @Test
    public void manage_threeLockRoundsWithoutACorrectPin_lockTheAccount() {
        OtpCheck last = null;
        for (int round = 0; round < LockoutPolicy.LOCKS_BEFORE_ACCOUNT_LOCK; round++) {
            for (int i = 0; i < MAX_ATTEMPTS; i++) {
                last = manageViewModel.unlockWithPin(WRONG);
            }
            clock.now = clock.now.plus(Duration.ofMinutes(LOCK_MINUTES)).plusSeconds(1);
        }

        assertEquals(OtpCheck.Status.ACCOUNT_LOCKED, last.getStatus());
        assertEquals(1, remote.lockedAccounts.size());
        assertEquals(UID, remote.lockedAccounts.get(0));
        assertEquals(AuditAction.LOCK_CUSTOMER, audit.logs.get(0).getAction()); // FakeAudit chèn log mới nhất lên đầu
        // Đã khóa tài khoản thì PIN đúng cũng không mở được
        assertEquals(OtpCheck.Status.ACCOUNT_LOCKED, manageViewModel.unlockWithPin(PIN).getStatus());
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
