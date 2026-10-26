package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.data.SmartOtpVerifier;
import com.example.mobilebanking.data.firebase.FirestoreAuthLockRepository;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountLookup;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountDirectoryRepository;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.example.mobilebanking.domain.rules.PinHasher;
import com.example.mobilebanking.domain.security.FaceVerifier;
import com.example.mobilebanking.domain.security.LivenessChallenge;
import com.example.mobilebanking.feature.authstep.AuthStepHost.OtpOutcome;
import com.example.mobilebanking.feature.transfer.TransferViewModel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Kịch bản của người dùng ở mức ViewModel: chuyển tiền, tới bước Smart OTP, nhập sai PIN liên tiếp. Dùng
 * {@link TransferViewModel} THẬT, {@code OtpAttempts}, {@link SmartOtpVerifier}, {@link SmartOtpManager} và
 * {@link FirestoreAuthLockRepository} thật; chỉ Keystore, SharedPreferences và Firestore là bản giả. Firestore giả giữ đúng
 * Rules v3.1 (mỗi lần sai chỉ +1 hoặc về 0) và đọc về TRỄ (kết quả đọc chỉ đến khi test gọi {@link FakeFirestore#settle()}).
 * {@link #restartApp()} dựng lại toàn bộ đối tượng trên CÙNG kho cục bộ và CÙNG server, như tắt rồi mở lại app.
 */
public class TransferOtpLockoutScenarioTest {

    private static final String UID = "cus-0901234567";
    private static final String PIN = "246810";
    private static final String WRONG = "135792";
    private static final Instant T0 = Instant.parse("2026-10-26T03:00:00Z");

    // ---- Hạ tầng giả ----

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

    /** Firestore giả cho users/{uid}: trạng thái server, unlockedAt, hàng đợi kết quả đọc và luật +1. */
    private static final class FakeFirestore implements FirestoreAuthLockRepository.Backend {
        LockoutPolicy.State server = LockoutPolicy.State.none();
        Instant unlockedAt;
        /** Từ chối mọi lệnh ghi (Rules chưa triển khai, mất mạng...). */
        boolean offline;
        final List<Integer> acceptedCounts = new ArrayList<>();
        int rejected;
        private final List<Runnable> pendingReads = new ArrayList<>();

        @Override
        public void read(@NonNull String userId, @NonNull Consumer<FirestoreAuthLockRepository.ServerDoc> onSuccess,
                         @NonNull Consumer<Exception> onFailure) {
            if (offline) {
                pendingReads.add(() -> onFailure.accept(new IllegalStateException("UNAVAILABLE")));
                return;
            }
            FirestoreAuthLockRepository.ServerDoc snapshot =
                    new FirestoreAuthLockRepository.ServerDoc(server, unlockedAt); // chụp lúc gửi lệnh đọc, giao sau
            pendingReads.add(() -> onSuccess.accept(snapshot));
        }

        @Override
        public void write(@NonNull String userId, @NonNull LockoutPolicy.State state, @NonNull Runnable onSuccess,
                          @NonNull Consumer<Exception> onFailure) {
            boolean plusOne = state.getFailedCount() == server.getFailedCount() + 1;
            boolean sameCount = state.getFailedCount() == server.getFailedCount();
            boolean reset = state.getFailedCount() == 0;
            if (offline || !(plusOne || sameCount || reset)) {
                rejected++;
                onFailure.accept(new SecurityException(offline ? "UNAVAILABLE" : "PERMISSION_DENIED (Rules: chỉ +1 hoặc về 0)"));
                return;
            }
            server = state;
            acceptedCounts.add(state.getFailedCount());
            onSuccess.run();
        }

        @Override
        public void lock(@NonNull String userId, @NonNull Runnable onSuccess, @NonNull Consumer<Exception> onFailure) {
            onSuccess.run();
        }

        /** Cán bộ mở khóa thật: server về 0 và ghi unlockedAt. */
        void officerUnlocks(Instant at) {
            server = LockoutPolicy.State.none();
            unlockedAt = at;
        }

        /** Giao hết các callback đọc đang chờ (kể cả callback sinh thêm lệnh đọc). */
        void settle() {
            while (!pendingReads.isEmpty()) {
                List<Runnable> batch = new ArrayList<>(pendingReads);
                pendingReads.clear();
                for (Runnable read : batch) {
                    read.run();
                }
            }
        }
    }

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

    private static <T> LiveData<Resource<T>> done(T value) {
        return new MutableLiveData<>(Resource.success(value));
    }

    private final MutableClock clock = new MutableClock();
    private final SmartOtpManagerTest.MemoryStore store = new SmartOtpManagerTest.MemoryStore();
    private final SmartOtpManagerTest.FlipVault vault = new SmartOtpManagerTest.FlipVault();
    private final FakeFirestore firestore = new FakeFirestore();
    private final List<String> logs = new ArrayList<>();
    private Supplier<LockoutPolicy> policySupplier = () -> LockoutPolicy.fromPolicyValues(5, 15);
    private boolean fixedCodeSwitch;
    private SmartOtpManager manager;
    private TransferViewModel transfer;

    @Before
    public void setUp() {
        // LiveData cần luồng chính: cho chạy ngay trên luồng test
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override
            public void executeOnDiskIO(@NonNull Runnable runnable) {
                runnable.run();
            }

            @Override
            public void postToMainThread(@NonNull Runnable runnable) {
                runnable.run();
            }

            @Override
            public boolean isMainThread() {
                return true;
            }
        });
        MavLock.setSink(logs::add);
        MavLock.screen("SmartOtpFragment[TransferViewModel]");
    }

    @After
    public void tearDown() {
        MavLock.setSink(null);
        MavLock.screen(null);
        ArchTaskExecutor.getInstance().setDelegate(null);
    }

    /** Lần đầu: kích hoạt Smart OTP rồi mở luồng chuyển tiền tới bước OTP. */
    private void startTransferAtOtpStep() {
        launch();
        assertTrue(manager.activate(UID, PIN));
    }

    /** Dựng lại mọi đối tượng (như tắt hẳn rồi mở lại app) trên cùng kho cục bộ và cùng server. */
    private void restartApp() {
        launch();
    }

    private void launch() {
        manager = new SmartOtpManager(store, vault, new PinHasher(1_000), new FirestoreAuthLockRepository(firestore),
                () -> policySupplier.get(), new Fakes.FakeAudit(), clock, new SecureRandom());
        SmartOtpVerifier verifier = new SmartOtpVerifier(manager, () -> fixedCodeSwitch);

        Bank vcb = new Bank("VCB", "Vietcombank", true);
        // Không có tài khoản nguồn nên khi OTP đúng/hủy ViewModel không chạy use case (runAsync thoát sớm)
        transfer = new TransferViewModel(new FakeAuth(), new AccountRepository() {
            @NonNull @Override public LiveData<Resource<List<Account>>> getAccounts(@NonNull String o) { return done(Collections.<Account>emptyList()); }
            @NonNull @Override public LiveData<Resource<Account>> getAccount(@NonNull String n) { return null; }
            @NonNull @Override public LiveData<List<Account>> accountsLive() { return null; }
            @Nullable @Override public Account findAccountNow(@NonNull String n) { return null; }
            @NonNull @Override public List<Account> findAccountsByOwner(@NonNull String o) { return Collections.emptyList(); }
            @NonNull @Override public List<Account> getAllAccountsNow() { return Collections.emptyList(); }
            @Override public boolean createAccount(@NonNull Account a) { return false; }
            @Override public void saveInstallments(@NonNull String n, @NonNull List<Installment> l) { }
            @NonNull @Override public LiveData<Resource<List<Installment>>> getInstallments(@NonNull String n) { return null; }
        }, new BeneficiaryRepository() {
            @NonNull @Override public LiveData<Resource<List<Beneficiary>>> getBeneficiaries(@NonNull String o) { return done(Collections.<Beneficiary>emptyList()); }
            @NonNull @Override public LiveData<Resource<Beneficiary>> add(@NonNull String o, @NonNull String b, @NonNull String a, @NonNull String n, @NonNull String al) { return null; }
            @NonNull @Override public LiveData<Resource<Boolean>> remove(@NonNull String o, @NonNull String id) { return null; }
        }, () -> done(Collections.singletonList(vcb)), new AccountDirectoryRepository() {
            @NonNull @Override public LiveData<Resource<AccountLookup>> lookup(@NonNull String b, @NonNull String a) { return null; }
        }, () -> done(Policy.simulatedDefault()), (TransferDeviceRepository) u -> false, null, verifier,
                new FaceVerifier() {
                    @NonNull @Override public List<LivenessChallenge> challenges() { return Collections.emptyList(); }
                    @Override public boolean verify(@NonNull String u) { return true; }
                });
        transfer.selectRecipient(new Recipient("VCB", "Vietcombank", "0123456789", "NGUYEN VAN A"));
        transfer.setAmountAndNote(5_000_000L, "tien an trua");
        assertTrue(transfer.isReadyForAuthentication());
        transfer.beginAuthentication();
    }

    /** Một lần gõ đủ 6 số ở màn Smart OTP; sau đó các callback đọc Firestore (bất đồng bộ) mới kịp về. */
    private OtpOutcome enter(String code) {
        OtpOutcome outcome = transfer.onOtpEntered(code);
        firestore.settle();
        return outcome;
    }

    /** Sai liên tiếp tới khi chạm ngưỡng: 4 lần báo còn N lần, lần thứ 5 kích hoạt khóa và hủy giao dịch. */
    private void wrongUntilLocked() {
        for (int attempt = 1; attempt <= 4; attempt++) {
            assertEquals(OtpOutcome.WRONG, enter(WRONG));
            assertEquals("Còn N lần sau lần sai thứ " + attempt, 5 - attempt, transfer.remainingOtpAttempts());
        }
        assertEquals(OtpOutcome.TOO_MANY, enter(WRONG));
    }

    private void newTransferAttempt() {
        transfer.beginAuthentication();
    }

    // ---- 1. Một ngưỡng cộng dồn ----

    @Test
    public void wrongPinsAccumulateToTheSingleThreshold_thenTheTransferIsCancelledAndLocked() {
        startTransferAtOtpStep();

        wrongUntilLocked();

        assertEquals(Duration.ofMinutes(15), transfer.otpAttempts().lockedFor());
        assertEquals(5, firestore.server.getFailedCount());
        assertEquals(T0.plus(Duration.ofMinutes(15)), firestore.server.getLockedUntil());
        // Quá ngưỡng: nhập tiếp (kể cả PIN ĐÚNG) đều bị chặn và không đếm thêm
        newTransferAttempt();
        for (int i = 0; i < 4; i++) {
            assertEquals(OtpOutcome.LOCKED, enter(i == 2 ? PIN : WRONG));
        }
        assertEquals(5, firestore.server.getFailedCount());
    }

    @Test
    public void thresholdAccumulatesAcrossTransferAttempts_notPerAttempt() {
        startTransferAtOtpStep();
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        newTransferAttempt();                                // chuyển tiền lại: bộ đếm KHÔNG về 0
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(2, transfer.remainingOtpAttempts());    // đã sai 3, còn 2
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.TOO_MANY, enter(WRONG));
    }

    // ---- 2. Tắt và tạo lại app ----

    @Test
    public void afterRestartingTheApp_theLockSurvives_evenWhenFirestoreNeverSawIt() {
        firestore.offline = true;                            // server không nhận gì, đọc cũng lỗi
        startTransferAtOtpStep();
        wrongUntilLocked();

        restartApp();

        assertEquals(OtpOutcome.LOCKED, enter(PIN));
        assertEquals(OtpOutcome.LOCKED, enter(PIN));
        assertTrue(store.getLockout(UID).getLockedUntil() != null);
        assertTrue(store.getLockSync(UID).isDirty());        // cờ chưa đồng bộ sống qua khởi động lại
    }

    // ---- 3. Server trả 0 không mở khóa ----

    @Test
    public void serverReportingZero_neverUnlocksALocalLock() {
        firestore.offline = true;
        startTransferAtOtpStep();
        wrongUntilLocked();
        firestore.offline = false;                           // có mạng lại, nhưng server vẫn là 0 vì chưa ai đồng bộ
        firestore.server = LockoutPolicy.State.none();
        restartApp();

        firestore.settle();
        for (int i = 0; i < 3; i++) {
            assertEquals("lần thử thứ " + (i + 1), OtpOutcome.LOCKED, enter(i == 0 ? WRONG : PIN));
        }
    }

    @Test
    public void serverCountersNeverLowerALocalCounterBelowTheThreshold() {
        startTransferAtOtpStep();
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        firestore.server = LockoutPolicy.State.none();       // ai đó (hoặc lỗi) đặt server về 0
        restartApp();
        firestore.settle();

        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(2, transfer.remainingOtpAttempts());    // đã sai 3 (không phải 1)
    }

    // ---- 4. Hết giờ thì mở ----

    @Test
    public void lockExpires_thenCorrectPinIsAcceptedAndCounterResets() {
        startTransferAtOtpStep();
        wrongUntilLocked();
        clock.now = T0.plus(Duration.ofMinutes(15)).plusSeconds(1);
        newTransferAttempt();

        assertEquals(OtpOutcome.ACCEPTED, enter(PIN));

        assertEquals(0, store.getLockout(UID).getFailedCount());
        assertEquals(0, firestore.server.getFailedCount());
    }

    @Test
    public void lockExpiresWhileFirestoreIsStillUnreachable_pinWorksAndResetIsQueued() {
        firestore.offline = true;
        startTransferAtOtpStep();
        wrongUntilLocked();
        clock.now = T0.plus(Duration.ofMinutes(15)).plusSeconds(1);
        restartApp();

        assertEquals(OtpOutcome.ACCEPTED, enter(PIN));

        assertEquals(0, store.getLockout(UID).getFailedCount());
        assertTrue(store.getLockSync(UID).isDirty());
    }

    // ---- 5. Cán bộ mở khóa (unlockedAt) ----

    @Test
    public void officerUnlock_withNewerUnlockedAt_unlocksAndResets() {
        startTransferAtOtpStep();
        wrongUntilLocked();
        clock.now = T0.plus(Duration.ofMinutes(2));
        firestore.officerUnlocks(T0.plus(Duration.ofMinutes(1)));   // sau lần sai gần nhất của máy
        restartApp();
        manager.syncLockState(UID);                          // như sau khi đăng nhập: đọc server
        firestore.settle();

        assertEquals(OtpOutcome.ACCEPTED, enter(PIN));

        assertEquals(0, store.getLockout(UID).getFailedCount());
        assertEquals(T0.plus(Duration.ofMinutes(1)), store.getLockSync(UID).getUnlockSeen());
    }

    @Test
    public void officerUnlock_olderThanTheLastLocalFailure_isIgnored() {
        startTransferAtOtpStep();
        clock.now = T0.plus(Duration.ofMinutes(10));
        wrongUntilLocked();                                  // lần sai gần nhất: T0 + 10 phút
        firestore.officerUnlocks(T0.plus(Duration.ofMinutes(1)));   // mở khóa CŨ hơn lần sai
        restartApp();
        manager.syncLockState(UID);
        firestore.settle();

        assertEquals(OtpOutcome.LOCKED, enter(PIN));
    }

    @Test
    public void officerUnlock_isAppliedOnce_laterFailuresStayEvenIfServerStillShowsTheOldMark() {
        startTransferAtOtpStep();
        wrongUntilLocked();
        clock.now = T0.plus(Duration.ofMinutes(2));
        firestore.officerUnlocks(T0.plus(Duration.ofMinutes(1)));
        restartApp();
        manager.syncLockState(UID);
        firestore.settle();
        assertEquals(OtpOutcome.WRONG, enter(WRONG));        // áp dụng mở khóa, rồi sai 1 lần

        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(3, transfer.remainingOtpAttempts());    // đã sai 2: mốc cũ không xóa bộ đếm lần nữa
    }

    // ---- 6. Ghi lỗi, có mạng thì đồng bộ lại ----

    @Test
    public void failedWritesAreReplayedStepByStep_whenTheNetworkComesBack() {
        firestore.offline = true;
        startTransferAtOtpStep();
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(0, firestore.server.getFailedCount());
        assertTrue(store.getLockSync(UID).isDirty());

        restartApp();                                        // tắt app, mở lại
        firestore.offline = false;                           // có mạng
        manager.syncLockState(UID);                          // như sau khi đăng nhập
        firestore.settle();

        assertEquals(3, firestore.server.getFailedCount());
        assertEquals(java.util.Arrays.asList(1, 2, 3), firestore.acceptedCounts);   // Rules +1 được tôn trọng
        assertFalse(store.getLockSync(UID).isDirty());
        assertEquals(3, store.getLockout(UID).getFailedCount());
    }

    @Test
    public void lockStartedOffline_isReplayedWithLockedUntilOnTheLastStep() {
        firestore.offline = true;
        startTransferAtOtpStep();
        wrongUntilLocked();
        firestore.offline = false;

        restartApp();
        enter(PIN);                                          // đang khóa: bị chặn, nhưng lần kiểm tra này đẩy phần chưa đồng bộ
        firestore.settle();

        assertEquals(5, firestore.server.getFailedCount());
        assertEquals(T0.plus(Duration.ofMinutes(15)), firestore.server.getLockedUntil());
        assertFalse(store.getLockSync(UID).isDirty());
    }

    // ---- Ngưỡng policy và mã cố định ----

    @Test
    public void policyReturnsZero_fallsBackToDefaultFiveInsteadOfCrashing() {
        policySupplier = () -> LockoutPolicy.fromPolicyValues(0, 0);
        startTransferAtOtpStep();

        wrongUntilLocked();

        assertTrue(joined(logs).contains("không hợp lệ"));
        assertTrue(joined(logs).contains("ngưỡng=5 nguồn=mặc định"));
    }

    @Test
    public void policyReturnsHugeThreshold_fallsBackToDefaultFiveSoItStillLocks() {
        policySupplier = () -> LockoutPolicy.fromPolicyValues(1_000_000, 15);
        startTransferAtOtpStep();

        wrongUntilLocked();

        assertEquals(5, firestore.server.getFailedCount());
    }

    @Test
    public void policyThresholdOfThree_isTheOnlyThreshold() {
        policySupplier = () -> LockoutPolicy.fromPolicyValues(3, 15);
        startTransferAtOtpStep();

        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(2, transfer.remainingOtpAttempts());
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(1, transfer.remainingOtpAttempts());
        assertEquals(OtpOutcome.TOO_MANY, enter(WRONG));
    }

    @Test
    public void debugFixedCodeSwitchOn_doesNotBypassAnActiveLock() {
        fixedCodeSwitch = true;
        startTransferAtOtpStep();
        wrongUntilLocked();
        newTransferAttempt();

        assertEquals("123456 không được vượt khóa", OtpOutcome.LOCKED, enter("123456"));
    }

    @Test
    public void everyVerification_writesOneMavLockLineWithScreenCountersThresholdAndFirestoreWrite() {
        startTransferAtOtpStep();

        enter(WRONG);

        String line = null;
        for (String candidate : logs) {
            if (candidate.startsWith("[verify]") && candidate.contains("kq=SAI")) {
                line = candidate;
            }
        }
        assertNotNull(logs.toString(), line);
        assertTrue(line, line.contains("màn=SmartOtpFragment[TransferViewModel]"));
        assertTrue(line, line.contains("trước=0"));
        assertTrue(line, line.contains("sau=1"));
        assertTrue(line, line.contains("ngưỡng=5 nguồn=policy/main"));
        assertTrue(line, line.contains("lockedUntil="));
        assertTrue(line, line.contains("ghiFirestore=GỬI qua FirestoreAuthLockRepository"));
        assertTrue(joined(logs), joined(logs).contains("[firestore.write] THÀNH CÔNG"));
    }

    private static String joined(List<String> lines) {
        return String.join("\n", lines);
    }
}
