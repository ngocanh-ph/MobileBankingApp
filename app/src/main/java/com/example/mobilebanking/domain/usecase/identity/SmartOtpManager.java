package com.example.mobilebanking.domain.usecase.identity;

import com.example.mobilebanking.domain.model.identity.OtpCheck;
import com.example.mobilebanking.domain.repository.identity.AuthLockRepository;
import com.example.mobilebanking.domain.repository.identity.SecretStore;
import com.example.mobilebanking.domain.repository.identity.SecretVault;
import com.example.mobilebanking.domain.rules.identity.LockoutPolicy;
import com.example.mobilebanking.domain.rules.identity.PinHasher;
import com.example.mobilebanking.domain.rules.identity.PinPolicy;
import com.example.mobilebanking.domain.rules.identity.Totp;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.function.Supplier;

/**
 * Smart OTP thật. Kích hoạt sinh secret 20 byte ngẫu nhiên, bọc bằng {@link SecretVault} (Android Keystore) và lưu PIN dạng
 * PBKDF2 có salt; secret không bao giờ rời thiết bị. Mở khóa bằng PIN (hoặc bằng secret đã giải mã qua vân tay) rồi sinh mã
 * TOTP (RFC 6238) và kiểm cửa sổ +-1 bước. Sai PIN được đếm theo {@link LockoutPolicy} (T6), đồng bộ lên
 * users/{uid} qua {@link AuthLockRepository}; vượt ngưỡng thì khóa tạm, rồi khóa tài khoản.
 *
 * <p>Lưu ý trung thực: không có server nên không có bên thứ hai kiểm mã TOTP; việc app tự sinh rồi tự kiểm chỉ bảo đảm
 * secret mở được và HMAC chạy đúng. Giá trị bảo mật thật nằm ở PIN băm chậm, khóa Keystore, khóa tạm và mã hiển thị ở màn
 * Quản lý Smart OTP cho một bên kiểm khác (server) sau này.
 */
public final class SmartOtpManager {

    public enum ChangeResult { OK, NOT_ACTIVE, WRONG_OLD_PIN, INVALID_NEW_PIN, SAME_AS_OLD, LOCKED }

    public enum DeactivateResult { OK, NOT_ACTIVE, CONFIRMATION_REQUIRED }

    /** Kết quả mở khóa: trạng thái kèm secret (chỉ khi OK). Người gọi phải xóa mảng sau khi dùng. */
    public static final class Unlock {
        private final OtpCheck check;
        private final byte[] secret;

        Unlock(@NonNull OtpCheck check, @Nullable byte[] secret) {
            this.check = check;
            this.secret = secret;
        }

        @NonNull
        public OtpCheck getCheck() {
            return check;
        }

        @Nullable
        public byte[] getSecret() {
            return secret;
        }
    }

    private final SecretStore store;
    private final SecretVault vault;
    private final PinHasher hasher;
    private final AuthLockRepository remote;
    private final Supplier<LockoutPolicy> lockoutPolicy;
    private final AuditTrail audit;
    private final Clock clock;
    private final SecureRandom random;

    public SmartOtpManager(@NonNull SecretStore store, @NonNull SecretVault vault, @NonNull PinHasher hasher,
                           @NonNull AuthLockRepository remote, @NonNull Supplier<LockoutPolicy> lockoutPolicy,
                           @NonNull AuditLogRepository auditLog, @NonNull Clock clock, @NonNull SecureRandom random) {
        this.store = store;
        this.vault = vault;
        this.hasher = hasher;
        this.remote = remote;
        this.lockoutPolicy = lockoutPolicy;
        this.audit = new AuditTrail(auditLog, clock);
        this.clock = clock;
        this.random = random;
    }

    public boolean isActive(@NonNull String userId) {
        return store.get(userId) != null;
    }

    /** Đã bọc secret bằng khóa sinh trắc học (khách bật mở khóa bằng vân tay). */
    public boolean hasBiometric(@NonNull String userId) {
        SecretStore.Credential credential = store.get(userId);
        return credential != null && credential.hasBiometric();
    }

    /**
     * Kích hoạt (hoặc đặt lại sau khi hủy): PIN phải đạt {@link PinPolicy}. Sinh secret mới nên mọi bản bọc sinh trắc cũ
     * không còn dùng được. false nếu PIN không hợp lệ.
     */
    public boolean activate(@NonNull String userId, @NonNull String pin) {
        if (PinPolicy.validate(pin) != null) {
            return false;
        }
        byte[] secret = new byte[Totp.SECRET_BYTES];
        random.nextBytes(secret);
        try {
            store.put(userId, new SecretStore.Credential(hasher.hash(pin), vault.seal(secret), null, null));
        } finally {
            Arrays.fill(secret, (byte) 0);
        }
        audit.record(userId, AuditAction.ACTIVATE_SMART_OTP, userId, Collections.singletonMap("active", "false"),
                Collections.singletonMap("active", "true"));
        return true;
    }

    // ---- Mở khóa và kiểm tra ----

    /** Mở khóa bằng PIN. Sai thì đếm; đúng thì reset bộ đếm và trả secret để người gọi dùng rồi xóa. */
    @NonNull
    public Unlock unlockWithPin(@NonNull String userId, @NonNull String pin) {
        SecretStore.Credential credential = store.get(userId);
        if (credential == null) {
            MavLock.d(logHead("unlockWithPin") + "kq=CHƯA KÍCH HOẠT (không có credential) -> không đếm, không ghi");
            return new Unlock(OtpCheck.notActive(), null);
        }
        LockoutPolicy policy = lockoutPolicy.get();
        Instant now = clock.instant();
        LockoutPolicy.State state = effectiveState(userId);
        OtpCheck blocked = blockedBy(userId, policy, state, now);
        if (blocked != null) {
            MavLock.d(logHead("unlockWithPin") + "kq=BỊ CHẶN " + blocked.getStatus() + " (không kiểm PIN, không đếm) "
                    + stateText("trạng thái", state) + policyText(policy) + " ghiFirestore=KHÔNG");
            return new Unlock(blocked, null);
        }
        if (!hasher.matches(pin, credential.getPinHash())) {
            OtpCheck failure = recordFailure(userId, policy, state, now);
            return new Unlock(failure, null);
        }
        return openSecret(userId, credential.getSealedSecret(), state, policy);
    }

    /** Mở khóa bằng PIN rồi kiểm mã TOTP; đây là bước xác nhận giao dịch. */
    @NonNull
    public OtpCheck authorizeWithPin(@NonNull String userId, @NonNull String pin) {
        Unlock unlock = unlockWithPin(userId, pin);
        return finishAuthorization(unlock.getCheck(), unlock.getSecret());
    }

    /**
     * Khách đã mở khóa bằng vân tay: secret do khóa Keystore gắn sinh trắc học giải mã. Vẫn tôn trọng khóa tạm; đúng thì
     * reset bộ đếm như khi nhập đúng PIN. Xóa mảng {@code secret} sau khi dùng.
     */
    @NonNull
    public OtpCheck authorizeWithSecret(@NonNull String userId, @NonNull byte[] secret) {
        SecretStore.Credential credential = store.get(userId);
        if (credential == null) {
            MavLock.d(logHead("authorizeWithSecret") + "kq=CHƯA KÍCH HOẠT -> không đếm, không ghi");
            return OtpCheck.notActive();
        }
        LockoutPolicy policy = lockoutPolicy.get();
        LockoutPolicy.State state = effectiveState(userId);
        OtpCheck blocked = blockedBy(userId, policy, state, clock.instant());
        if (blocked != null) {
            MavLock.d(logHead("authorizeWithSecret") + "kq=BỊ CHẶN " + blocked.getStatus() + " "
                    + stateText("trạng thái", state) + policyText(policy) + " ghiFirestore=KHÔNG");
            return blocked;
        }
        byte[] expected = vault.open(credential.getSealedSecret());
        try {
            // Secret do khóa sinh trắc giải mã phải đúng bằng secret đã kích hoạt (chống bản bọc cũ hoặc bị tráo)
            if (expected == null || !java.security.MessageDigest.isEqual(expected, secret)) {
                MavLock.d(logHead("authorizeWithSecret") + "kq=SECRET KHÔNG KHỚP (bản bọc sinh trắc cũ/bị tráo) -> không đếm");
                return OtpCheck.notActive();
            }
        } finally {
            if (expected != null) {
                Arrays.fill(expected, (byte) 0);
            }
        }
        String write = persistState(userId, policy.onSuccess(), false);
        MavLock.d(logHead("authorizeWithSecret") + "kq=ĐÚNG (vân tay) " + stateText("trước", state) + " "
                + stateText("sau", policy.onSuccess()) + policyText(policy) + " ghiFirestore=" + write);
        return finishAuthorization(OtpCheck.ok(), secret.clone());
    }

    private OtpCheck finishAuthorization(@NonNull OtpCheck check, @Nullable byte[] secret) {
        if (!check.isOk() || secret == null) {
            return check;
        }
        try {
            long now = clock.instant().getEpochSecond();
            // Tự kiểm: mã vừa sinh phải đạt kiểm tra cửa sổ +-1 (phát hiện secret hỏng)
            String code = Totp.generate(secret, now);
            return Totp.verify(secret, code, now, Totp.DEFAULT_WINDOW) ? OtpCheck.ok() : OtpCheck.notActive();
        } finally {
            Arrays.fill(secret, (byte) 0);
        }
    }

    private Unlock openSecret(String userId, byte[] sealed, LockoutPolicy.State state, LockoutPolicy policy) {
        byte[] secret = vault.open(sealed);
        if (secret == null) {
            // Khóa Keystore không còn hoặc dữ liệu bị sửa: phải kích hoạt lại
            MavLock.d(logHead("unlockWithPin") + "kq=PIN ĐÚNG nhưng không mở được secret (Keystore) -> NOT_ACTIVE");
            return new Unlock(OtpCheck.notActive(), null);
        }
        String write = "KHÔNG (bộ đếm đã bằng 0, không cần ghi)";
        if (state.getFailedCount() > 0 || state.getLockedUntil() != null) {
            write = persistState(userId, policy.onSuccess(), false);
        }
        MavLock.d(logHead("unlockWithPin") + "kq=ĐÚNG " + stateText("trước", state) + " "
                + stateText("sau", policy.onSuccess()) + policyText(policy) + " ghiFirestore=" + write);
        return new Unlock(OtpCheck.ok(), secret);
    }

    /** Mã TOTP hiện tại (6 số) từ secret đã mở khóa, để màn Quản lý Smart OTP hiển thị. */
    @NonNull
    public String currentCode(@NonNull byte[] secret) {
        return Totp.generate(secret, clock.instant().getEpochSecond());
    }

    public int secondsRemaining() {
        return Totp.secondsRemaining(clock.instant().getEpochSecond());
    }

    // ---- Trạng thái khóa ----

    /** Trạng thái đếm sai hiện hành (cục bộ đã đồng bộ với server) để màn hình báo "còn bao lâu". */
    @NonNull
    public OtpCheck lockStatus(@NonNull String userId) {
        LockoutPolicy policy = lockoutPolicy.get();
        OtpCheck blocked = blockedBy(userId, policy, effectiveState(userId), clock.instant());
        return blocked == null ? OtpCheck.ok() : blocked;
    }

    @Nullable
    private OtpCheck blockedBy(String userId, LockoutPolicy policy, LockoutPolicy.State state, Instant now) {
        if (remoteAccountLocked(userId)) {
            return OtpCheck.accountLocked(); // cán bộ đã khóa (hoặc máy khác tự khóa): không xác thực được gì
        }
        if (policy.reachesAccountLock(state)) {
            return OtpCheck.accountLocked();
        }
        if (policy.isLocked(state, now)) {
            return OtpCheck.locked(policy.remaining(state, now));
        }
        return null;
    }

    private OtpCheck recordFailure(String userId, LockoutPolicy policy, LockoutPolicy.State state, Instant now) {
        LockoutPolicy.Failure failure = policy.onFailure(state, now);
        String write = persistState(userId, failure.getState(), true);
        MavLock.d(logHead("unlockWithPin") + "kq=SAI " + stateText("trước", state) + " "
                + stateText("sau", failure.getState()) + policyText(policy) + " khóaTạm=" + failure.isTemporarilyLocked()
                + " khóaTàiKhoản=" + failure.isAccountLocked() + " ghiFirestore=" + write);
        if (failure.isAccountLocked()) {
            try {
                remote.lockAccount(userId);
            } catch (RuntimeException ignored) {
                // mất mạng: bộ đếm cục bộ vẫn chặn, lần có mạng sau sẽ đồng bộ
            }
            try {
                audit.record(userId, AuditAction.LOCK_CUSTOMER, userId,
                        java.util.Collections.singletonMap("status", "ACTIVE"),
                        java.util.Collections.singletonMap("status", "LOCKED"));
            } catch (RuntimeException ignored) {
                // audit lỗi không được làm mất việc khóa
            }
            return OtpCheck.accountLockedNow();
        }
        if (failure.isTemporarilyLocked()) {
            return OtpCheck.lockedNow(policy.remaining(failure.getState(), now));
        }
        return OtpCheck.wrong(policy.attemptsLeft(failure.getState()));
    }

    private boolean remoteAccountLocked(String userId) {
        try {
            return remote.readAccountLocked(userId);
        } catch (RuntimeException e) {
            return false; // không đọc được: dùng bộ đếm cục bộ
        }
    }

    /** Gọi sau đăng nhập / khi có mạng: áp dụng mở khóa của cán bộ và thử ghi lại phần chưa đồng bộ. */
    public void syncLockState(@NonNull String userId) {
        effectiveState(userId);
    }

    /**
     * Trạng thái dùng để CHẶN. Nguồn sự thật là bộ đếm và lockedUntil lưu cục bộ (bọc Keystore, sống qua tắt app). Dữ liệu
     * từ server KHÔNG BAO GIỜ hạ bộ đếm hay xóa khóa cục bộ (chỉ được nâng lên, ví dụ máy khác ghi thêm lần sai), trừ hai
     * trường hợp:
     * (a) lockedUntil cục bộ đã quá hạn và không còn gì chưa đồng bộ: nhận số của server;
     * (b) cán bộ mở khóa thật: users.unlockedAt trên server lớn hơn lần sai gần nhất của máy và lớn hơn mốc đã áp dụng.
     * Nếu còn thay đổi chưa gửi lên server (cờ dirty bền vững) thì thử ghi lại ngay.
     */
    @NonNull
    private LockoutPolicy.State effectiveState(String userId) {
        LockoutPolicy.State local = store.getLockout(userId);
        SecretStore.LockSync sync = store.getLockSync(userId);
        Instant now = clock.instant();
        LockoutPolicy.State server = null;
        Instant unlockedAt = null;
        try {
            server = remote.read(userId);
            unlockedAt = remote.readUnlockedAt(userId);
        } catch (RuntimeException ignored) {
            // dùng bộ đếm cục bộ
        }

        // (b) cán bộ mở khóa thật
        if (unlockedAt != null && isAfter(unlockedAt, sync.getUnlockSeen()) && isAfter(unlockedAt, sync.getLastFailureAt())) {
            LockoutPolicy.State cleared = LockoutPolicy.State.none();
            store.putLockout(userId, cleared);
            store.putLockSync(userId, sync.withDirty(false).withUnlockSeen(unlockedAt));
            MavLock.d(logHead("effectiveState") + "cán bộ mở khóa: unlockedAt=" + unlockedAt + " > lần sai gần nhất "
                    + sync.getLastFailureAt() + " -> xóa bộ đếm cục bộ " + stateText("trước", local));
            return cleared;
        }

        LockoutPolicy.State result = local;
        if (server != null) {
            boolean expired = local.getLockedUntil() != null && !now.isBefore(local.getLockedUntil());
            if (expired && !sync.isDirty()) {
                result = server; // (a) khóa cục bộ đã hết hạn
            } else {
                result = local.mergedWith(server); // chỉ nâng lên, không bao giờ hạ
            }
            if (!server.equals(local) && !result.equals(server)) {
                MavLock.d(logHead("effectiveState") + "server " + stateText("server", server) + " KHÔNG được hạ bộ đếm cục bộ "
                        + stateText("cục bộ", local) + (sync.isDirty() ? " (chưa đồng bộ)" : ""));
            }
        }
        if (!result.equals(local)) {
            store.putLockout(userId, result);
        }
        if (sync.isDirty()) {
            pushPending(userId, result);
        }
        return result;
    }

    private static boolean isAfter(Instant value, @Nullable Instant other) {
        return other == null || value.isAfter(other);
    }

    /** Thử gửi lại trạng thái cục bộ lên server (gọi mỗi lần kiểm tra khi cờ dirty còn bật). */
    private void pushPending(String userId, LockoutPolicy.State state) {
        if (remote == AuthLockRepository.NONE) {
            store.putLockSync(userId, store.getLockSync(userId).withDirty(false));
            return;
        }
        MavLock.d(logHead("pushPending") + "còn thay đổi chưa đồng bộ -> thử ghi lại " + stateText("trạng thái", state));
        sendToServer(userId, state);
    }

    private void sendToServer(String userId, LockoutPolicy.State state) {
        try {
            remote.write(userId, state, ok -> {
                if (ok) {
                    synchronized (SmartOtpManager.this) {
                        if (store.getLockout(userId).equals(state)) {
                            store.putLockSync(userId, store.getLockSync(userId).withDirty(false));
                        }
                    }
                }
            });
        } catch (RuntimeException e) {
            // giữ cờ dirty, thử lại lần sau
        }
    }

    /** Ghi cục bộ (bền vững) kèm cờ chưa đồng bộ, rồi gửi lên server; trả mô tả để ghi log. */
    private String persistState(String userId, LockoutPolicy.State state, boolean failure) {
        synchronized (this) {
            store.putLockout(userId, state);
            SecretStore.LockSync sync = store.getLockSync(userId).withDirty(true);
            store.putLockSync(userId, failure ? sync.withLastFailureAt(clock.instant()) : sync);
        }
        if (remote == AuthLockRepository.NONE) {
            store.putLockSync(userId, store.getLockSync(userId).withDirty(false));
            return "KHÔNG (AuthLockRepository.NONE: chế độ mock, chỉ lưu cục bộ)";
        }
        sendToServer(userId, state);
        return "GỬI qua " + remote.getClass().getSimpleName() + " (kết quả xem dòng [firestore.write])";
    }

    // ---- Log MAV_LOCK ----

    private static String logHead(String op) {
        return "[verify] màn=" + MavLock.currentScreen() + " hàm=" + op + " ";
    }

    private static String stateText(String label, LockoutPolicy.State state) {
        return label + "=" + state.getFailedCount() + " lockedUntil=" + state.getLockedUntil();
    }

    private static String policyText(LockoutPolicy policy) {
        return " ngưỡng=" + policy.getMaxAttempts() + " nguồn=" + policy.getSource();
    }

    /** Ảnh chụp trạng thái khóa để màn nhập PIN (build debug) hiện "Sai N / ngưỡng M, khóa đến HH:mm". */
    public static final class Diagnostics {
        public final int failedCount;
        public final int maxAttempts;
        public final String source;
        @Nullable
        public final Instant lockedUntil;

        Diagnostics(int failedCount, int maxAttempts, String source, @Nullable Instant lockedUntil) {
            this.failedCount = failedCount;
            this.maxAttempts = maxAttempts;
            this.source = source;
            this.lockedUntil = lockedUntil;
        }
    }

    @NonNull
    public Diagnostics diagnostics(@NonNull String userId) {
        LockoutPolicy policy = lockoutPolicy.get();
        LockoutPolicy.State state = effectiveState(userId);
        return new Diagnostics(state.getFailedCount(), policy.getMaxAttempts(), policy.getSource(),
                state.getLockedUntil());
    }

    // ---- PIN, sinh trắc, hủy ----

    /** Kiểm PIN hiện tại (đếm sai như mọi lần mở khóa); true nếu đúng. */
    public boolean verifyPin(@NonNull String userId, @NonNull String pin) {
        return authorizeWithPin(userId, pin).isOk();
    }

    @NonNull
    public ChangeResult changePin(@NonNull String userId, @NonNull String oldPin, @NonNull String newPin) {
        SecretStore.Credential credential = store.get(userId);
        if (credential == null) {
            return ChangeResult.NOT_ACTIVE;
        }
        OtpCheck check = authorizeWithPin(userId, oldPin);
        if (check.isBlocked()) {
            return check.getStatus() == OtpCheck.Status.NOT_ACTIVE ? ChangeResult.NOT_ACTIVE : ChangeResult.LOCKED;
        }
        if (!check.isOk()) {
            return ChangeResult.WRONG_OLD_PIN;
        }
        if (PinPolicy.validate(newPin) != null) {
            return ChangeResult.INVALID_NEW_PIN;
        }
        if (oldPin.equals(newPin)) {
            return ChangeResult.SAME_AS_OLD;
        }
        SecretStore.Credential latest = store.get(userId);
        if (latest == null) {
            return ChangeResult.NOT_ACTIVE;
        }
        store.put(userId, latest.withPinHash(hasher.hash(newPin)));
        audit.record(userId, AuditAction.CHANGE_SMART_OTP_PIN, userId, Collections.<String, String>emptyMap(),
                Collections.singletonMap("pinChanged", "true"));
        return ChangeResult.OK;
    }

    /** Lưu bản bọc secret bằng khóa sinh trắc học (do lớp Android tạo sau khi khách qua BiometricPrompt). */
    public void storeBiometricBlob(@NonNull String userId, @NonNull byte[] blob, @NonNull byte[] iv) {
        SecretStore.Credential credential = store.get(userId);
        if (credential != null) {
            store.put(userId, credential.withBiometric(blob, iv));
        }
    }

    /** Bỏ bản bọc sinh trắc (khách tắt công tắc, hoặc vân tay đã đổi nên khóa bị vô hiệu). */
    public void clearBiometric(@NonNull String userId) {
        SecretStore.Credential credential = store.get(userId);
        if (credential != null && credential.hasBiometric()) {
            store.put(userId, credential.withBiometric(null, null));
        }
    }

    @Nullable
    public SecretStore.Credential credentialOf(@NonNull String userId) {
        return store.get(userId);
    }

    /** Hủy kích hoạt Smart OTP; {@code confirmed} là khách đã xác nhận (nhập lại mật khẩu đăng nhập ở màn hình). */
    @NonNull
    public DeactivateResult deactivate(@NonNull String userId, boolean confirmed) {
        if (!isActive(userId)) {
            return DeactivateResult.NOT_ACTIVE;
        }
        if (!confirmed) {
            return DeactivateResult.CONFIRMATION_REQUIRED;
        }
        store.clear(userId);
        audit.record(userId, AuditAction.DEACTIVATE_SMART_OTP, userId,
                Collections.singletonMap("active", "true"), Collections.singletonMap("active", "false"));
        return DeactivateResult.OK;
    }
}
