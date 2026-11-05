package com.example.mobilebanking.feature.withdraw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.data.InMemoryTransferLedger;
import com.example.mobilebanking.data.MockOtpVerifier;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AuthMethod;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.TransferFailure;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.domain.security.OtpCheck;
import com.example.mobilebanking.domain.security.OtpVerifier;
import com.example.mobilebanking.domain.usecase.TransactionService;
import com.example.mobilebanking.domain.usecase.WithdrawUseCase;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.example.mobilebanking.feature.authstep.AuthStepHost;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Khối 13B: trạng thái và luồng xác thực của màn Rút tiền (chọn tài khoản, kiểm tra số tiền, OTP, quét mặt, kết quả). */
public class WithdrawViewModelTest {

    @Rule
    public final InstantLiveDataRule liveData = new InstantLiveDataRule();

    private static final String UID = "u1";
    private static final String CHECKING = "3344345334";
    private static final String CHECKING_2 = "7788120944";
    private static final String SAVING = "5566001122";
    private static final Instant NOW = Instant.now();

    private static final class TestLedger extends InMemoryTransferLedger {
        void addAccount(Account account) {
            seedAccount(account);
        }
    }

    private final Policy policy = Policy.simulatedDefault();
    private final User user = new User(UID, "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER, "0012345");
    private TestLedger ledger;
    private MutableLiveData<Resource<List<Account>>> accountsLive;
    private boolean newDevice;
    private OtpCheck nextOtp;
    private WithdrawViewModel viewModel;

    @Before
    public void setUp() {
        ledger = new TestLedger();
        ledger.addAccount(Account.checking(CHECKING, UID, "Thanh toán chính", 55_255_000L));
        ledger.addAccount(Account.checking(CHECKING_2, UID, "Thanh toán phụ", 5_000_000L));
        ledger.addAccount(Account.saving(SAVING, UID, "Tiết kiệm 6 tháng", 30_000_000L, 5.2, 6,
                java.time.LocalDate.now().plusMonths(3)));
        accountsLive = new MutableLiveData<>(Resource.success(ledger.getAccounts()));
        nextOtp = OtpCheck.ok();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        TransactionService service = new TransactionService(ledger, clock, new TransferLimitRule(policy));
        OtpVerifier verifier = new OtpVerifier() {
            @Override
            public boolean verify(@NonNull String userId, @NonNull String code) {
                return MockOtpVerifier.ACCEPTED_CODE.equals(code);
            }

            @NonNull
            @Override
            public OtpCheck check(@NonNull String userId, @NonNull String code) {
                return nextOtp;
            }
        };
        viewModel = new WithdrawViewModel(new FakeAuth(user), new FakeAccounts(), () -> {
            MutableLiveData<Resource<Policy>> live = new MutableLiveData<>();
            live.setValue(Resource.success(policy));
            return live;
        }, userId -> newDevice, new WithdrawUseCase(ledger, service, clock), verifier);
    }

    // ---- chọn tài khoản ----

    @Test
    public void onlyCheckingAccountsAreOffered_andFirstIsSelected() {
        List<Account> offered = viewModel.getCheckingAccounts().getValue();

        assertNotNull(offered);
        assertEquals(2, offered.size());
        for (Account account : offered) {
            assertFalse(SAVING.equals(account.getNumber()));
        }
        assertEquals(CHECKING, viewModel.getSourceAccount().getValue().getNumber());
    }

    @Test
    public void preselect_picksAccountOpenedFromDetail_andIgnoresUnknownOrSaving() {
        viewModel.preselect(CHECKING_2);
        assertEquals(CHECKING_2, viewModel.getSourceAccount().getValue().getNumber());

        viewModel.preselect(SAVING); // không phải tài khoản thanh toán: về tài khoản đầu tiên
        assertEquals(CHECKING, viewModel.getSourceAccount().getValue().getNumber());

        viewModel.preselect("");
        assertEquals(CHECKING, viewModel.getSourceAccount().getValue().getNumber());
    }

    // ---- kiểm tra số tiền ----

    @Test
    public void validate_reportsBalanceAndLimitErrors() {
        assertTrue(viewModel.validate(500_000L).isValid());
        assertEquals(ValidationResult.Code.INSUFFICIENT_BALANCE, viewModel.validate(60_000_000L).getCode());
        assertEquals(ValidationResult.Code.AMOUNT_NOT_POSITIVE, viewModel.validate(0).getCode());
        viewModel.setSourceAccount(Account.checking(CHECKING, UID, "Hạn mức nhỏ", 50_000_000L,
                com.example.mobilebanking.domain.model.AccountStatus.ACTIVE, 10_000_000L, 10_000_000L, 0L, null));
        assertEquals(ValidationResult.Code.EXCEEDS_PER_TXN_LIMIT, viewModel.validate(12_000_000L).getCode());
    }

    @Test
    public void faceId_makesSmallWithdrawalFaceSufficient_butNeverALargeOne() {
        com.example.mobilebanking.core.security.FaceIdSetting.setSource(uid -> true);
        try {
            AuthRequirement small = viewModel.authRequirement(500_000L);
            assertTrue(small.faceId);
            assertTrue(small.faceSufficient());
            assertTrue(small.startsWithFace());

            AuthRequirement big = viewModel.authRequirement(12_000_000L);
            assertTrue(big.startsWithFace());
            assertFalse(big.faceSufficient()); // giao dịch lớn vẫn bắt buộc Smart OTP sau khi quét mặt
        } finally {
            com.example.mobilebanking.core.security.FaceIdSetting.setSource(null);
        }
    }

    @Test
    public void faceIdOff_keepsOtpFirstForSmallWithdrawal() {
        AuthRequirement small = viewModel.authRequirement(500_000L);
        assertFalse(small.faceId);
        assertFalse(small.startsWithFace());
    }

    @Test
    public void authRequirement_needsFaceOnlyAboveThresholdOrNewDevice() {
        assertFalse(viewModel.authRequirement(500_000L).biometric);
        assertFalse(viewModel.authRequirement(10_000_000L).biometric);

        AuthRequirement big = viewModel.authRequirement(12_000_000L);
        assertTrue(big.biometric);
        assertTrue(big.reasons.contains(BiometricRule.Reason.AMOUNT_OVER_PER_TXN));
        assertEquals(policy.getBiometricPerTxn(), big.perTxnThreshold);

        newDevice = true;
        assertTrue(viewModel.authRequirement(500_000L).reasons.contains(BiometricRule.Reason.NEW_DEVICE));
    }

    // ---- xác thực và kết quả ----

    @Test
    public void notReadyUntilAuthenticationStartedWithAnAmount() {
        assertFalse(viewModel.isReadyForAuthentication());
        viewModel.setAmountAndNote(500_000L, "");
        assertFalse(viewModel.isReadyForAuthentication());
        viewModel.beginAuthentication();
        assertTrue(viewModel.isReadyForAuthentication());
    }

    @Test
    public void correctOtp_withdraws500k_andReportsSuccess() throws Exception {
        viewModel.setAmountAndNote(500_000L, "  Rút chi tiêu ");
        viewModel.beginAuthentication();

        Boolean success = enterOtpAndAwait();

        assertEquals(Boolean.TRUE, success);
        WithdrawViewModel.Result result = viewModel.getLastResult().getValue();
        assertTrue(result.isSuccess());
        assertEquals(500_000L, result.amount);
        assertEquals("Thanh toán chính", result.accountName);
        assertEquals(Long.valueOf(54_755_000L), result.transaction.getFromBalanceAfter());
        assertEquals(AuthMethod.OTP, result.transaction.getAuthMethod());
        assertEquals(54_755_000L, ledger.findAccount(CHECKING).getBalance());
    }

    @Test
    public void bigAmount_withFace_succeedsWithOtpFace() throws Exception {
        viewModel.setAmountAndNote(12_000_000L, "");
        viewModel.beginAuthentication();
        assertTrue(viewModel.completeFaceVerification());

        Boolean success = enterOtpAndAwait();

        assertEquals(Boolean.TRUE, success);
        assertEquals(AuthMethod.OTP_FACE, viewModel.getLastResult().getValue().transaction.getAuthMethod());
        assertEquals(43_255_000L, ledger.findAccount(CHECKING).getBalance());
    }

    @Test
    public void bigAmount_skippingFace_isRejectedAndMoneyUntouched() throws Exception {
        viewModel.setAmountAndNote(12_000_000L, "");
        viewModel.beginAuthentication();

        Boolean success = enterOtpAndAwait(); // vượt qua màn quét mặt (giả lập bỏ qua): use case vẫn chặn

        assertEquals(Boolean.FALSE, success);
        assertEquals(TransferFailure.FACE_REQUIRED, viewModel.getLastResult().getValue().failure);
        assertEquals(55_255_000L, ledger.findAccount(CHECKING).getBalance());
    }

    @Test
    public void insufficientBalance_reportsFailureWithReason() throws Exception {
        viewModel.setSourceAccount(ledger.findAccount(CHECKING_2));
        viewModel.setAmountAndNote(8_000_000L, "");
        viewModel.beginAuthentication();

        Boolean success = enterOtpAndAwait();

        assertEquals(Boolean.FALSE, success);
        WithdrawViewModel.Result result = viewModel.getLastResult().getValue();
        assertFalse(result.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, result.failure);
        assertNotNull(result.transaction); // dấu vết FAILED có mã tham chiếu
        assertEquals(Transaction.Status.FAILED, result.transaction.getStatus());
        assertEquals(5_000_000L, ledger.findAccount(CHECKING_2).getBalance());
    }

    @Test
    public void wrongOtp_doesNotWithdraw_andCountsRemainingAttempts() {
        viewModel.setAmountAndNote(500_000L, "");
        viewModel.beginAuthentication();
        nextOtp = OtpCheck.wrong(4);

        AuthStepHost.OtpOutcome outcome = viewModel.onOtpEntered("000000");

        assertEquals(AuthStepHost.OtpOutcome.WRONG, outcome);
        assertEquals(4, viewModel.remainingOtpAttempts());
        assertNull(viewModel.getLastResult().getValue());
        assertEquals(55_255_000L, ledger.findAccount(CHECKING).getBalance());
    }

    @Test
    public void tooManyWrongOtps_cancelsWithoutMovingMoney() throws Exception {
        viewModel.setAmountAndNote(500_000L, "");
        viewModel.beginAuthentication();
        nextOtp = OtpCheck.lockedNow(Duration.ofMinutes(5));
        CountDownLatch done = new CountDownLatch(1);
        Boolean[] seen = new Boolean[1];
        observeResult(done, seen);

        AuthStepHost.OtpOutcome outcome = viewModel.onOtpEntered("000000");
        assertTrue(done.await(5, TimeUnit.SECONDS));

        assertEquals(AuthStepHost.OtpOutcome.TOO_MANY, outcome);
        assertEquals(Boolean.FALSE, seen[0]);
        assertEquals(TransferFailure.OTP_ATTEMPTS_EXCEEDED, viewModel.getLastResult().getValue().failure);
        assertEquals(55_255_000L, ledger.findAccount(CHECKING).getBalance());
    }

    @Test
    public void faceExhausted_cancelsWithFaceVerifyFailed() throws Exception {
        viewModel.setAmountAndNote(12_000_000L, "");
        viewModel.beginAuthentication();
        CountDownLatch done = new CountDownLatch(1);
        Boolean[] seen = new Boolean[1];
        observeResult(done, seen);

        viewModel.onFaceExhausted();
        assertTrue(done.await(5, TimeUnit.SECONDS));

        assertEquals(Boolean.FALSE, seen[0]);
        assertEquals(TransferFailure.FACE_VERIFY_FAILED, viewModel.getLastResult().getValue().failure);
        assertEquals(55_255_000L, ledger.findAccount(CHECKING).getBalance());
    }

    @Test
    public void newAttemptAfterBusinessFailure_getsNewTxnId() throws Exception {
        viewModel.setAmountAndNote(8_000_000L, "");
        viewModel.setSourceAccount(ledger.findAccount(CHECKING_2));
        viewModel.beginAuthentication();
        String first = viewModel.currentTransactionId();
        enterOtpAndAwait(); // INSUFFICIENT_BALANCE: lỗi nghiệp vụ, lượt sau là giao dịch mới

        viewModel.beginAuthentication();

        assertFalse(first.equals(viewModel.currentTransactionId()));
    }

    // ---- tiện ích ----

    @Nullable
    private Boolean enterOtpAndAwait() throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        Boolean[] seen = new Boolean[1];
        observeResult(done, seen);
        AuthStepHost.OtpOutcome outcome = viewModel.onOtpEntered(MockOtpVerifier.ACCEPTED_CODE);
        assertEquals(AuthStepHost.OtpOutcome.ACCEPTED, outcome);
        assertTrue("Hết thời gian chờ kết quả rút tiền", done.await(5, TimeUnit.SECONDS));
        return seen[0];
    }

    private void observeResult(CountDownLatch done, Boolean[] seen) {
        viewModel.getAuthResultEvents().observeForever(event -> {
            Boolean content = event.getContentIfNotHandled();
            if (content != null) {
                seen[0] = content;
                done.countDown();
            }
        });
    }

    // ---- bản giả ----

    private static final class FakeAuth implements AuthRepository {
        private final User current;

        FakeAuth(User current) {
            this.current = current;
        }

        @Nullable
        @Override
        public User getCurrentUser() {
            return current;
        }

        @NonNull
        @Override
        public LiveData<Resource<LoginResult>> login(@NonNull String loginId, @NonNull String password) {
            throw new UnsupportedOperationException();
        }

        @NonNull
        @Override
        public LiveData<Resource<Boolean>> requestPasswordReset(@NonNull String phone) {
            throw new UnsupportedOperationException();
        }

        @NonNull
        @Override
        public LiveData<Resource<LoginResult>> verifyDeviceBiometric(@NonNull String userId) {
            throw new UnsupportedOperationException();
        }

        @NonNull
        @Override
        public LiveData<Resource<Boolean>> setupSmartOtp(@NonNull String userId, @NonNull String pin) {
            throw new UnsupportedOperationException();
        }

        @NonNull
        @Override
        public LiveData<Resource<LoginResult>> loginWithBiometric(@NonNull String loginId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void completeLogin(@NonNull String userId) {
        }

        @Override
        public void logout() {
        }
    }

    private final class FakeAccounts implements AccountRepository {
        @NonNull
        @Override
        public LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid) {
            return accountsLive;
        }

        @NonNull
        @Override
        public LiveData<Resource<Account>> getAccount(@NonNull String accountNumber) {
            throw new UnsupportedOperationException();
        }

        @NonNull
        @Override
        public LiveData<List<Account>> accountsLive() {
            throw new UnsupportedOperationException();
        }

        @Nullable
        @Override
        public Account findAccountNow(@NonNull String accountNumber) {
            return ledger.findAccount(accountNumber);
        }

        @NonNull
        @Override
        public List<Account> findAccountsByOwner(@NonNull String ownerUid) {
            return new ArrayList<>(ledger.getAccounts());
        }

        @NonNull
        @Override
        public List<Account> getAllAccountsNow() {
            return new ArrayList<>(ledger.getAccounts());
        }

        @Override
        public boolean createAccount(@NonNull Account account) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> installments) {
            throw new UnsupportedOperationException();
        }

        @NonNull
        @Override
        public LiveData<Resource<List<Installment>>> getInstallments(@NonNull String accountNumber) {
            throw new UnsupportedOperationException();
        }
    }
}
