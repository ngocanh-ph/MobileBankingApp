package com.example.mobilebanking.domain.usecase.identity;

import com.example.mobilebanking.domain.model.identity.OtpCheck;
import com.example.mobilebanking.domain.repository.identity.AuthLockRepository;
import com.example.mobilebanking.domain.repository.identity.SecretStore;
import com.example.mobilebanking.domain.repository.identity.SecretVault;
import com.example.mobilebanking.domain.rules.identity.LockoutPolicy;
import com.example.mobilebanking.domain.rules.identity.PinHasher;
import com.example.mobilebanking.domain.rules.identity.Totp;
import com.example.mobilebanking.testing.Fakes;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.officer.AuditAction;

import org.junit.Before;
import org.junit.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SmartOtpManager thật qua SecretStore/SecretVault giả (Keystore nằm sau interface nên chạy được bằng JUnit): kích hoạt,
 * PIN băm, mở khóa, TOTP, đếm sai và khóa tạm, khóa tài khoản, đồng bộ với server, sinh trắc, đổi PIN, hủy kích hoạt.
 */
public class SmartOtpManagerTest {

    private static final String UID = "u1";
    private static final String PIN = "246810";
    private static final Instant T0 = Instant.parse("2026-10-26T03:00:00Z");

    /** Kho trong bộ nhớ. */
    public static final class MemoryStore implements SecretStore {
        final Map<String, Credential> credentials = new HashMap<>();
        final Map<String, LockoutPolicy.State> lockouts = new HashMap<>();

        @Nullable
        @Override
        public Credential get(@NonNull String userId) {
            return credentials.get(userId);
        }

        @Override
        public void put(@NonNull String userId, @NonNull Credential credential) {
            credentials.put(userId, credential);
        }

        @Override
        public void clear(@NonNull String userId) {
            credentials.remove(userId);
        }

        @NonNull
        @Override
        public LockoutPolicy.State getLockout(@NonNull String userId) {
            LockoutPolicy.State state = lockouts.get(userId);
            return state == null ? LockoutPolicy.State.none() : state;
        }

        @Override
        public void putLockout(@NonNull String userId, @NonNull LockoutPolicy.State state) {
            lockouts.put(userId, state);
        }

        final Map<String, LockSync> syncs = new HashMap<>();

        @NonNull
        @Override
        public LockSync getLockSync(@NonNull String userId) {
            LockSync sync = syncs.get(userId);
            return sync == null ? LockSync.none() : sync;
        }

        @Override
        public void putLockSync(@NonNull String userId, @NonNull LockSync sync) {
            syncs.put(userId, sync);
        }
    }

    /** "Mã hóa" bằng đảo bit: đủ để kiểm tra bản bọc khác bản rõ và dữ liệu bị sửa thì mở không ra. */
    public static final class FlipVault implements SecretVault {
        boolean broken;

        @NonNull
        @Override
        public byte[] seal(@NonNull byte[] plain) {
            byte[] out = new byte[plain.length + 1];
            out[0] = 0x5A;
            for (int i = 0; i < plain.length; i++) {
                out[i + 1] = (byte) ~plain[i];
            }
            return out;
        }

        @Nullable
        @Override
        public byte[] open(@NonNull byte[] sealed) {
            if (broken || sealed.length < 1 || sealed[0] != 0x5A) {
                return null;
            }
            byte[] plain = new byte[sealed.length - 1];
            for (int i = 0; i < plain.length; i++) {
                plain[i] = (byte) ~sealed[i + 1];
            }
            return plain;
        }
    }

    /** Server giả: có thể đặt sẵn trạng thái (cán bộ mở khóa) và ghi lại các lần ghi. */
    public static final class FakeRemote implements AuthLockRepository {
        LockoutPolicy.State server;
        Instant unlockedAt;
        boolean accountLocked;
        public final List<LockoutPolicy.State> writes = new ArrayList<>();

        @Nullable
        @Override
        public Instant readUnlockedAt(@NonNull String userId) {
            return unlockedAt;
        }
        final List<String> lockedAccounts = new ArrayList<>();

        @Override
        public boolean readAccountLocked(@NonNull String userId) {
            return accountLocked;
        }

        @Nullable
        @Override
        public LockoutPolicy.State read(@NonNull String userId) {
            return server;
        }

        @Override
        public void write(@NonNull String userId, @NonNull LockoutPolicy.State state) {
            writes.add(state);
            server = state;
        }

        @Override
        public void lockAccount(@NonNull String userId) {
            lockedAccounts.add(userId);
        }
    }

    private static final class MutableClock extends Clock {
        Instant now = T0;

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MemoryStore store = new MemoryStore();
    private final FlipVault vault = new FlipVault();
    private final FakeRemote remote = new FakeRemote();
    private final MutableClock clock = new MutableClock();
    private final Fakes.FakeAudit audit = new Fakes.FakeAudit();
    private SmartOtpManager manager;

    @Before
    public void setUp() {
        manager = new SmartOtpManager(store, vault, new PinHasher(1_000), remote, () -> new LockoutPolicy(5, 15),
                audit, clock, new SecureRandom());
    }

    private void wrongPins(int times) {
        for (int i = 0; i < times; i++) {
            manager.authorizeWithPin(UID, "135792");
        }
    }

    // ---- Kích hoạt ----

    @Test
    public void activate_storesOnlyAHashedPinAndAnEncryptedSecret() {
        assertFalse(manager.isActive(UID));
        assertTrue(manager.activate(UID, PIN));
        assertTrue(manager.isActive(UID));

        SecretStore.Credential credential = store.get(UID);
        assertNotNull(credential);
        assertTrue(credential.getPinHash().startsWith("pbkdf2-sha256$"));
        assertFalse(credential.getPinHash().contains(PIN));
        assertEquals(Totp.SECRET_BYTES + 1, credential.getSealedSecret().length);
        assertFalse(credential.hasBiometric());
        assertEquals(AuditAction.ACTIVATE_SMART_OTP, audit.logs.get(0).getAction());
        assertFalse(audit.logs.get(0).getAfter().toString().contains(PIN));
    }

    @Test
    public void activate_rejectsWeakAndMalformedPins() {
        for (String pin : new String[]{"12345", "1234567", "12ab56", "111111", "123456", "654321", "000000"}) {
            assertFalse("PIN " + pin, manager.activate(UID, pin));
        }
        assertFalse(manager.isActive(UID));
    }

    @Test
    public void everyActivationGeneratesAFreshSecret() {
        manager.activate(UID, PIN);
        byte[] first = manager.unlockWithPin(UID, PIN).getSecret();
        manager.activate(UID, PIN);
        byte[] second = manager.unlockWithPin(UID, PIN).getSecret();
        assertEquals(Totp.SECRET_BYTES, first.length);
        assertFalse(java.util.Arrays.equals(first, second));
    }

    // ---- Mở khóa và TOTP ----

    @Test
    public void unlockWithPin_returnsASecretThatProducesAVerifiableTotp() {
        manager.activate(UID, PIN);
        SmartOtpManager.Unlock unlock = manager.unlockWithPin(UID, PIN);

        assertTrue(unlock.getCheck().isOk());
        byte[] secret = unlock.getSecret();
        String code = manager.currentCode(secret);
        assertEquals(6, code.length());
        long now = T0.getEpochSecond();
        assertTrue(Totp.verify(secret, code, now));
        assertTrue(Totp.verify(secret, code, now + 30)); // đồng hồ lệch một bước vẫn nhận
        assertFalse(Totp.verify(secret, code, now + 90)); // lệch quá cửa sổ thì không
        assertEquals(Totp.secondsRemaining(now), manager.secondsRemaining());
    }

    @Test
    public void authorizeWithPin_isTheTransactionConfirmation() {
        manager.activate(UID, PIN);
        assertTrue(manager.authorizeWithPin(UID, PIN).isOk());
        assertTrue(manager.verifyPin(UID, PIN));
        assertFalse(manager.verifyPin(UID, "246811"));
        assertEquals(OtpCheck.Status.NOT_ACTIVE, manager.authorizeWithPin("someone-else", PIN).getStatus());
    }

    @Test
    public void tamperedOrLostKeystoreKey_meansSmartOtpMustBeSetUpAgain() {
        manager.activate(UID, PIN);
        vault.broken = true;
        assertEquals(OtpCheck.Status.NOT_ACTIVE, manager.authorizeWithPin(UID, PIN).getStatus());
    }

    // ---- Chống brute force (T6) ----

    @Test
    public void wrongPins_areCountedAndTheFifthLocksTemporarily() {
        manager.activate(UID, PIN);
        OtpCheck first = manager.authorizeWithPin(UID, "135792");
        assertEquals(OtpCheck.Status.WRONG, first.getStatus());
        assertEquals(4, first.getAttemptsLeft());
        assertEquals(3, manager.authorizeWithPin(UID, "135792").getAttemptsLeft());
        wrongPins(2);

        OtpCheck locked = manager.authorizeWithPin(UID, "135792");
        assertEquals(OtpCheck.Status.LOCKED, locked.getStatus());
        assertEquals(Duration.ofMinutes(15), locked.getLockedFor());
        assertEquals(5, store.getLockout(UID).getFailedCount());
    }

    @Test
    public void whileLocked_evenTheCorrectPinIsRefusedAndNothingIsCounted() {
        manager.activate(UID, PIN);
        wrongPins(5);
        clock.now = T0.plus(Duration.ofMinutes(5));

        OtpCheck attempt = manager.authorizeWithPin(UID, PIN);
        assertEquals(OtpCheck.Status.LOCKED, attempt.getStatus());
        assertEquals(Duration.ofMinutes(10), attempt.getLockedFor());
        assertEquals(5, store.getLockout(UID).getFailedCount());
        assertEquals(OtpCheck.Status.LOCKED, manager.lockStatus(UID).getStatus());
    }

    @Test
    public void afterTheLockExpires_theCorrectPinWorksAndResetsTheCounter() {
        manager.activate(UID, PIN);
        wrongPins(5);
        clock.now = T0.plus(Duration.ofMinutes(15));

        assertTrue(manager.authorizeWithPin(UID, PIN).isOk());
        assertEquals(LockoutPolicy.State.none(), store.getLockout(UID));
        assertEquals(OtpCheck.Status.OK, manager.lockStatus(UID).getStatus());
    }

    @Test
    public void aCorrectPinBeforeTheLimitResetsTheCountToo() {
        manager.activate(UID, PIN);
        wrongPins(4);
        assertTrue(manager.authorizeWithPin(UID, PIN).isOk());
        assertEquals(0, store.getLockout(UID).getFailedCount());
        assertEquals(4, manager.authorizeWithPin(UID, "135792").getAttemptsLeft());
    }

    @Test
    public void fifteenWrongPins_lockTheAccountAndTellTheServer() {
        manager.activate(UID, PIN);
        for (int round = 0; round < 3; round++) {
            wrongPins(5);
            clock.now = clock.now.plus(Duration.ofMinutes(16));
        }
        assertEquals(OtpCheck.Status.ACCOUNT_LOCKED, manager.authorizeWithPin(UID, PIN).getStatus());
        assertEquals(1, remote.lockedAccounts.size());
        assertEquals(UID, remote.lockedAccounts.get(0));
    }

    @Test
    public void counterIsMirroredToTheServerOnEveryChange() {
        manager.activate(UID, PIN);
        wrongPins(2);
        assertEquals(2, remote.server.getFailedCount());
        manager.authorizeWithPin(UID, PIN);
        assertEquals(LockoutPolicy.State.none(), remote.server);
    }

    @Test
    public void whenTheServerIsReadable_anOfficerUnlockWithNewerUnlockedAtTakesEffectOnThisDevice() {
        manager.activate(UID, PIN);
        wrongPins(5);
        assertEquals(OtpCheck.Status.LOCKED, manager.lockStatus(UID).getStatus());

        clock.now = T0.plusSeconds(60);
        remote.server = LockoutPolicy.State.none(); // cán bộ mở khóa: bộ đếm về 0 và có dấu unlockedAt
        remote.unlockedAt = T0.plusSeconds(30);
        assertTrue(manager.authorizeWithPin(UID, PIN).isOk());
        assertEquals(LockoutPolicy.State.none(), store.getLockout(UID));
    }

    @Test
    public void whenAnOfficerLockedTheCustomer_correctPinIsRefusedUntilUnlocked() {
        manager.activate(UID, PIN);
        remote.accountLocked = true; // cán bộ khóa: users.status LOCKED trên server
        assertEquals(OtpCheck.Status.ACCOUNT_LOCKED, manager.authorizeWithPin(UID, PIN).getStatus());
        assertEquals(OtpCheck.Status.ACCOUNT_LOCKED, manager.lockStatus(UID).getStatus());
        assertEquals(LockoutPolicy.State.none(), store.getLockout(UID)); // không đếm sai khi bị chặn
        remote.accountLocked = false;
        assertTrue(manager.authorizeWithPin(UID, PIN).isOk());
    }

    @Test
    public void aServerCounterOfZeroWithoutUnlockedAt_neverUnlocksTheDevice() {
        manager.activate(UID, PIN);
        wrongPins(5);

        remote.server = LockoutPolicy.State.none(); // lệch/lỗi đồng bộ, không phải cán bộ mở khóa
        remote.unlockedAt = null;

        assertEquals(OtpCheck.Status.LOCKED, manager.authorizeWithPin(UID, PIN).getStatus());
        assertEquals(5, store.getLockout(UID).getFailedCount());
    }

    @Test
    public void unlockedAtOlderThanTheLastLocalFailure_isIgnored() {
        manager.activate(UID, PIN);
        clock.now = T0.plusSeconds(120);
        wrongPins(5);

        remote.server = LockoutPolicy.State.none();
        remote.unlockedAt = T0.plusSeconds(30);

        assertEquals(OtpCheck.Status.LOCKED, manager.authorizeWithPin(UID, PIN).getStatus());
    }

    @Test
    public void whenOffline_theLocalCounterStillBlocks() {
        manager.activate(UID, PIN);
        remote.server = null;
        wrongPins(5);
        remote.server = null; // vẫn không đọc được
        assertEquals(OtpCheck.Status.LOCKED, manager.authorizeWithPin(UID, PIN).getStatus());
    }

    @Test
    public void deactivatingAndReactivatingDoesNotEraseTheLockout() {
        manager.activate(UID, PIN);
        wrongPins(5);
        manager.deactivate(UID, true);
        remote.server = null;
        manager.activate(UID, "135790");
        assertEquals(OtpCheck.Status.LOCKED, manager.authorizeWithPin(UID, "135790").getStatus());
    }

    // ---- Vân tay ----

    @Test
    public void biometric_blobIsStoredAndClearedWithoutTouchingThePin() {
        manager.activate(UID, PIN);
        assertFalse(manager.hasBiometric(UID));
        manager.storeBiometricBlob(UID, new byte[]{1, 2, 3}, new byte[]{9, 9});
        assertTrue(manager.hasBiometric(UID));
        assertArrayEquals(new byte[]{1, 2, 3}, manager.credentialOf(UID).getBiometricBlob());
        assertTrue(manager.verifyPin(UID, PIN));

        manager.clearBiometric(UID);
        assertFalse(manager.hasBiometric(UID));
        assertTrue(manager.verifyPin(UID, PIN));
    }

    @Test
    public void authorizeWithSecret_acceptsOnlyTheActivatedSecretAndRespectsLocks() {
        manager.activate(UID, PIN);
        byte[] secret = manager.unlockWithPin(UID, PIN).getSecret();

        assertTrue(manager.authorizeWithSecret(UID, secret.clone()).isOk());
        byte[] other = secret.clone();
        other[0] ^= 1;
        assertEquals(OtpCheck.Status.NOT_ACTIVE, manager.authorizeWithSecret(UID, other).getStatus());

        wrongPins(5);
        assertEquals(OtpCheck.Status.LOCKED, manager.authorizeWithSecret(UID, secret.clone()).getStatus());
    }

    @Test
    public void authorizeWithSecret_resetsTheCounterLikeACorrectPin() {
        manager.activate(UID, PIN);
        byte[] secret = manager.unlockWithPin(UID, PIN).getSecret();
        wrongPins(3);
        assertTrue(manager.authorizeWithSecret(UID, secret.clone()).isOk());
        assertEquals(0, store.getLockout(UID).getFailedCount());
    }

    // ---- Đổi PIN, hủy kích hoạt ----

    @Test
    public void changePin_checksTheOldPinThePolicyAndKeepsTheSecret() {
        assertEquals(SmartOtpManager.ChangeResult.NOT_ACTIVE, manager.changePin(UID, PIN, "135790"));
        manager.activate(UID, PIN);
        byte[] secretBefore = manager.unlockWithPin(UID, PIN).getSecret();

        assertEquals(SmartOtpManager.ChangeResult.WRONG_OLD_PIN, manager.changePin(UID, "000000", "135790"));
        assertEquals(SmartOtpManager.ChangeResult.INVALID_NEW_PIN, manager.changePin(UID, PIN, "22"));
        assertEquals(SmartOtpManager.ChangeResult.INVALID_NEW_PIN, manager.changePin(UID, PIN, "111111"));
        assertEquals(SmartOtpManager.ChangeResult.INVALID_NEW_PIN, manager.changePin(UID, PIN, "123456"));
        assertEquals(SmartOtpManager.ChangeResult.SAME_AS_OLD, manager.changePin(UID, PIN, PIN));
        assertEquals(SmartOtpManager.ChangeResult.OK, manager.changePin(UID, PIN, "135790"));

        assertTrue(manager.verifyPin(UID, "135790"));
        assertFalse(manager.verifyPin(UID, PIN));
        assertArrayEquals(secretBefore, manager.unlockWithPin(UID, "135790").getSecret());
        assertEquals(AuditAction.CHANGE_SMART_OTP_PIN, audit.logs.get(0).getAction());
        assertFalse(audit.logs.get(0).getAfter().toString().contains("135790"));
    }

    @Test
    public void changePin_wrongOldPinsCountTowardsTheLockAndLockedRefusesEvenTheRightOne() {
        manager.activate(UID, PIN);
        for (int i = 0; i < 5; i++) {
            manager.changePin(UID, "000000", "135790");
        }
        assertEquals(SmartOtpManager.ChangeResult.LOCKED, manager.changePin(UID, PIN, "135790"));
    }

    @Test
    public void deactivate_needsConfirmationAndRequiresASetupAgain() {
        assertEquals(SmartOtpManager.DeactivateResult.NOT_ACTIVE, manager.deactivate(UID, true));
        manager.activate(UID, PIN);
        assertEquals(SmartOtpManager.DeactivateResult.CONFIRMATION_REQUIRED, manager.deactivate(UID, false));
        assertTrue(manager.isActive(UID));
        assertEquals(SmartOtpManager.DeactivateResult.OK, manager.deactivate(UID, true));
        assertFalse(manager.isActive(UID));
        assertNull(manager.credentialOf(UID));
        assertEquals(OtpCheck.Status.NOT_ACTIVE, manager.authorizeWithPin(UID, PIN).getStatus());
        assertEquals(AuditAction.DEACTIVATE_SMART_OTP, audit.logs.get(0).getAction());
        assertTrue(manager.activate(UID, "580172"));
        assertTrue(manager.verifyPin(UID, "580172"));
    }

    @Test
    public void differentUsersHaveIndependentSecretsPinsAndCounters() {
        manager.activate(UID, PIN);
        manager.activate("u2", "135790");
        wrongPins(5);
        assertEquals(OtpCheck.Status.LOCKED, manager.authorizeWithPin(UID, PIN).getStatus());
        remote.server = null; // FakeRemote chỉ giữ một trạng thái chung; ở đây xét riêng bộ đếm cục bộ của từng người
        assertTrue(manager.authorizeWithPin("u2", "135790").isOk());
        assertNotEquals(store.get(UID).getPinHash(), store.get("u2").getPinHash());
    }
}
