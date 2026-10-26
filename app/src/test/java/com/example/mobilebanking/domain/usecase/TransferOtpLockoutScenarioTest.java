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
import com.example.mobilebanking.domain.repository.BankRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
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
 * hai điều kiện của Rules v3: mỗi lần sai chỉ được tăng đúng 1 (hoặc về 0), và đọc về TRỄ (kết quả đọc chỉ đến khi test
 * gọi {@link FakeFirestore#deliverReads()}, giống callback bất đồng bộ thật).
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

    /** Firestore giả cho users/{uid}: trạng thái server + hàng đợi kết quả đọc + luật +1. */
    private static final class FakeFirestore implements FirestoreAuthLockRepository.Backend {
        LockoutPolicy.State server = LockoutPolicy.State.none();
        /** Từ chối mọi lệnh ghi (Rules chưa triển khai, mất quyền...). */
        boolean rejectAllWrites;
        /** Số lệnh ghi kế tiếp bị lỗi tạm thời (mất mạng) trước khi hoạt động lại. */
        int transientFailures;
        final List<LockoutPolicy.State> acceptedWrites = new ArrayList<>();
        final List<String> rejectedWrites = new ArrayList<>();
        private final List<Runnable> pendingReads = new ArrayList<>();

        @Override
        public void read(@NonNull String userId, @NonNull Consumer<LockoutPolicy.State> onSuccess,
                         @NonNull Consumer<Exception> onFailure) {
            LockoutPolicy.State snapshot = server; // chụp lúc gửi lệnh đọc, giao sau
            pendingReads.add(() -> onSuccess.accept(snapshot));
        }

        @Override
        public void write(@NonNull String userId, @NonNull LockoutPolicy.State state, @NonNull Runnable onSuccess,
                          @NonNull Consumer<Exception> onFailure) {
            if (rejectAllWrites) {
                rejectedWrites.add("count=" + state.getFailedCount() + " PERMISSION_DENIED");
                onFailure.accept(new SecurityException("PERMISSION_DENIED"));
                return;
            }
            if (transientFailures > 0) {
                transientFailures--;
                rejectedWrites.add("count=" + state.getFailedCount() + " UNAVAILABLE");
                onFailure.accept(new IllegalStateException("UNAVAILABLE"));
                return;
            }
            boolean plusOne = state.getFailedCount() == server.getFailedCount() + 1;
            boolean reset = state.getFailedCount() == 0;
            if (!plusOne && !reset) {
                rejectedWrites.add("count=" + state.getFailedCount() + " PERMISSION_DENIED (Rules: chỉ +1 hoặc về 0, server="
                        + server.getFailedCount() + ")");
                onFailure.accept(new SecurityException("PERMISSION_DENIED"));
                return;
            }
            server = state;
            acceptedWrites.add(state);
            onSuccess.run();
        }

        @Override
        public void lock(@NonNull String userId, @NonNull Runnable onSuccess, @NonNull Consumer<Exception> onFailure) {
            onSuccess.run();
        }

        void deliverReads() {
            List<Runnable> batch = new ArrayList<>(pendingReads);
            pendingReads.clear();
            for (Runnable read : batch) {
                read.run();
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

    /** Dựng luồng "chuyển tiền tới bước Smart OTP" sau khi test đã chọn ngưỡng. */
    private void startTransferAtOtpStep() {
        manager = new SmartOtpManager(store, new SmartOtpManagerTest.FlipVault(), new PinHasher(1_000),
                new FirestoreAuthLockRepository(firestore), () -> policySupplier.get(), new Fakes.FakeAudit(), clock,
                new SecureRandom());
        assertTrue(manager.activate(UID, PIN));
        SmartOtpVerifier verifier = new SmartOtpVerifier(manager, () -> fixedCodeSwitch);

        Bank vcb = new Bank("VCB", "Vietcombank", true);
        // Không có tài khoản nguồn nên khi OTP đúng/quá lần ViewModel không chạy use case (runAsync thoát sớm)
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
        firestore.deliverReads();
        return outcome;
    }

    private void newTransferAttempt() {
        transfer.beginAuthentication();
    }

    // ---- Kịch bản ----

    @Test
    public void fiveWrongPins_acrossTwoAttempts_lockAtTheThresholdAndNothingIsAcceptedAfter() {
        startTransferAtOtpStep();

        assertEquals(OtpOutcome.WRONG, enter(WRONG));      // 1
        assertEquals(OtpOutcome.WRONG, enter(WRONG));      // 2
        assertEquals(OtpOutcome.TOO_MANY, enter(WRONG));   // 3: hết 3 lần của lượt xác thực -> giao dịch thất bại
        newTransferAttempt();                              // chuyển tiền lại, tới bước OTP
        assertEquals(OtpOutcome.WRONG, enter(WRONG));      // 4
        assertEquals(OtpOutcome.LOCKED, enter(WRONG));     // 5 = ngưỡng -> khóa tạm
        assertTrue(transfer.otpAttempts().lockedFor().compareTo(Duration.ofMinutes(15)) <= 0);
        assertEquals(5, firestore.server.getFailedCount());
        assertEquals(T0.plus(Duration.ofMinutes(15)), firestore.server.getLockedUntil());

        // Quá ngưỡng: nhập tiếp (kể cả PIN ĐÚNG) đều bị chặn, bộ đếm không đổi
        for (int i = 0; i < 4; i++) {
            assertEquals(OtpOutcome.LOCKED, enter(i == 2 ? PIN : WRONG));
        }
        assertEquals(5, firestore.server.getFailedCount());
        assertFalse(logs.isEmpty());
    }

    @Test
    public void firestoreRejectsEveryWrite_localCounterStillLocksAtTheThreshold() {
        firestore.rejectAllWrites = true; // ví dụ Rules v3 chưa triển khai: PERMISSION_DENIED ở mọi lệnh ghi
        startTransferAtOtpStep();

        OtpOutcome last = null;
        for (int i = 1; i <= 5; i++) {
            if (i == 4) {
                newTransferAttempt();
            }
            last = enter(WRONG);
        }

        assertEquals("sau 5 PIN sai phải bị khóa dù Firestore từ chối ghi (server vẫn là 0)", OtpOutcome.LOCKED, last);
        // Lần thử lúc đang khóa không ghi gì, nên kết quả đọc cũ (server=0) về sau đó từng xóa sạch khóa cục bộ
        for (int i = 0; i < 3; i++) {
            assertEquals("lần thử thứ " + (i + 1) + " sau khi khóa", OtpOutcome.LOCKED, enter(i == 0 ? WRONG : PIN));
        }
        assertEquals(0, firestore.server.getFailedCount());
    }

    @Test
    public void oneTransientWriteFailure_thenRulesPlusOneRejectsTheRest_localCounterStillLocks() {
        startTransferAtOtpStep();
        assertEquals(OtpOutcome.WRONG, enter(WRONG));      // ghi 1 -> thành công (server=1)
        firestore.transientFailures = 1;
        assertEquals(OtpOutcome.WRONG, enter(WRONG));      // ghi 2 -> lỗi (server=1, máy=2)

        assertEquals(OtpOutcome.TOO_MANY, enter(WRONG));   // 3 (ghi 3 bị Rules từ chối: 3 != 1+1)
        newTransferAttempt();
        assertEquals(OtpOutcome.WRONG, enter(WRONG));      // 4
        assertEquals(OtpOutcome.LOCKED, enter(WRONG));     // 5

        assertFalse(firestore.rejectedWrites.isEmpty());
        for (int i = 0; i < 3; i++) {
            assertEquals("lần thử thứ " + (i + 1) + " sau khi khóa", OtpOutcome.LOCKED, enter(i == 0 ? WRONG : PIN));
        }
    }

    @Test
    public void policyReturnsZero_fallsBackToDefaultFiveInsteadOfCrashing() {
        policySupplier = () -> LockoutPolicy.fromPolicyValues(0, 0);
        startTransferAtOtpStep();

        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.TOO_MANY, enter(WRONG));
        newTransferAttempt();
        assertEquals(OtpOutcome.WRONG, enter(WRONG));
        assertEquals(OtpOutcome.LOCKED, enter(WRONG));
        assertTrue(joined(logs).contains("không hợp lệ"));
        assertTrue(joined(logs).contains("ngưỡng=5 nguồn=mặc định"));
    }

    @Test
    public void policyReturnsHugeThreshold_fallsBackToDefaultFiveSoItStillLocks() {
        policySupplier = () -> LockoutPolicy.fromPolicyValues(1_000_000, 15);
        startTransferAtOtpStep();

        for (int i = 1; i <= 5; i++) {
            if (i == 4) {
                newTransferAttempt();
            }
            enter(WRONG);
        }

        assertEquals(OtpOutcome.LOCKED, enter(WRONG));
        assertEquals(5, firestore.server.getFailedCount());
    }

    @Test
    public void debugFixedCodeSwitchOn_doesNotBypassAnActiveLock() {
        fixedCodeSwitch = true;
        startTransferAtOtpStep();
        for (int i = 1; i <= 5; i++) {
            if (i == 4) {
                newTransferAttempt();
            }
            enter(WRONG);
        }
        assertEquals(OtpOutcome.LOCKED, enter(WRONG));

        assertEquals("123456 không được vượt khóa", OtpOutcome.LOCKED, enter("123456"));
    }

    @Test
    public void lockExpires_thenCorrectPinIsAcceptedAndCounterResets() {
        startTransferAtOtpStep();
        for (int i = 1; i <= 5; i++) {
            if (i == 4) {
                newTransferAttempt();
            }
            enter(WRONG);
        }
        clock.now = T0.plus(Duration.ofMinutes(15)).plusSeconds(1);
        newTransferAttempt();

        assertEquals(OtpOutcome.ACCEPTED, enter(PIN));

        assertEquals(0, firestore.server.getFailedCount());
    }

    @Test
    public void everyVerification_writesOneMavLockLineWithScreenCountersThresholdAndFirestoreWrite() {
        startTransferAtOtpStep();

        enter(WRONG);

        String line = null;
        for (String candidate : logs) {
            if (candidate.startsWith("[verify]")) {
                line = candidate;
            }
        }
        assertNotNull(line);
        assertTrue(line, line.contains("màn=SmartOtpFragment[TransferViewModel]"));
        assertTrue(line, line.contains("kq=SAI"));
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
