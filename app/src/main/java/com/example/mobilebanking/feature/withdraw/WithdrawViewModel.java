package com.example.mobilebanking.feature.withdraw;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.face.FaceAttempts;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.TransferFailure;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.domain.security.OtpVerifier;
import com.example.mobilebanking.domain.usecase.PaymentResult;
import com.example.mobilebanking.domain.usecase.RetryableTxnId;
import com.example.mobilebanking.domain.usecase.WithdrawUseCase;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.example.mobilebanking.feature.authstep.AuthStepHost;
import com.example.mobilebanking.feature.authstep.OtpAttempts;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Luồng Rút tiền của khách (gắn với withdraw_graph): chọn tài khoản thanh toán, số tiền, ghi chú, rồi xác thực (quét mặt
 * khi {@link BiometricRule} yêu cầu, sau đó Smart OTP) dùng chung các màn của chuyển tiền qua {@link AuthStepHost}. Quy
 * tắc nghiệp vụ nằm ở {@link WithdrawUseCase}; lớp này chỉ giữ trạng thái màn hình và kết quả.
 */
public class WithdrawViewModel extends ViewModel implements AuthStepHost {

    private static final long PROCESSING_DELAY_MS = 700;

    /** Kết quả cuối để màn thành công hoặc thất bại hiển thị (giữ qua xoay màn hình). */
    public static final class Result {
        public final long amount;
        @NonNull
        public final String accountName;
        @Nullable
        public final Transaction transaction;
        @Nullable
        public final TransferFailure failure;

        Result(long amount, @NonNull String accountName, @Nullable Transaction transaction,
               @Nullable TransferFailure failure) {
            this.amount = amount;
            this.accountName = accountName;
            this.transaction = transaction;
            this.failure = failure;
        }

        public boolean isSuccess() {
            return failure == null && transaction != null;
        }
    }

    private final TransferDeviceRepository devices;
    private final WithdrawUseCase useCase;
    private final OtpVerifier otpVerifier;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final User user;

    private final MutableLiveData<Policy> policy = new MutableLiveData<>();
    private final MutableLiveData<List<Account>> checkingAccounts = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Account> source = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> loadErrors = new MutableLiveData<>();
    private final LiveData<Resource<Policy>> policySource;
    private final LiveData<Resource<List<Account>>> accountsSource;
    private final Observer<Resource<Policy>> policyObserver;
    private final Observer<Resource<List<Account>>> accountsObserver;

    private final MutableLiveData<Boolean> processing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> resultEvents = new MutableLiveData<>();
    private final MutableLiveData<Result> lastResult = new MutableLiveData<>();
    private final RetryableTxnId txnIds = new RetryableTxnId();
    private final OtpAttempts attempts = new OtpAttempts();
    private final FaceAttempts faceAttempts = new FaceAttempts();

    private long amount;
    private String note = "";
    private boolean otpVerified;
    private boolean faceVerified;
    /** Tài khoản đã chọn lúc bắt đầu xác thực; số dư có thể đổi trong lúc chờ nên không dùng {@link #source} để ghi nhận. */
    private String requestAccountNumber;
    /** Tài khoản mở từ Chi tiết tài khoản: được chọn sẵn khi danh sách tải xong. */
    private String preferredAccountNumber;

    public WithdrawViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                             @NonNull PolicyRepository policyRepository, @NonNull TransferDeviceRepository devices,
                             @NonNull WithdrawUseCase useCase, @NonNull OtpVerifier otpVerifier) {
        this.devices = devices;
        this.useCase = useCase;
        this.otpVerifier = otpVerifier;
        this.user = auth.getCurrentUser();
        String uid = user == null ? "" : user.getId();

        policySource = policyRepository.getPolicy();
        policyObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                policy.setValue(resource.data);
            } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
                loadErrors.setValue(new Event<>(resource.message));
            }
        };
        policySource.observeForever(policyObserver);

        accountsSource = accounts.getAccounts(uid);
        accountsObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                List<Account> checking = new ArrayList<>();
                for (Account account : resource.data) {
                    if (account.getType() == AccountType.CHECKING) {
                        checking.add(account);
                    }
                }
                checkingAccounts.setValue(checking);
                Account current = source.getValue();
                if (current == null && !checking.isEmpty()) {
                    source.setValue(preferred(checking));
                } else if (current != null) {
                    // Giữ tài khoản đang chọn nhưng lấy số dư và hạn mức mới nhất (sau khi rút)
                    for (Account account : checking) {
                        if (account.getNumber().equals(current.getNumber())) {
                            source.setValue(account);
                            break;
                        }
                    }
                }
            } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
                loadErrors.setValue(new Event<>(resource.message));
            }
        };
        accountsSource.observeForever(accountsObserver);
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
        policySource.removeObserver(policyObserver);
        accountsSource.removeObserver(accountsObserver);
    }

    // ---- dữ liệu cho màn Rút tiền ----

    @NonNull
    public LiveData<Account> getSourceAccount() {
        return source;
    }

    public void setSourceAccount(@NonNull Account account) {
        source.setValue(account);
    }

    /** Chọn sẵn tài khoản có số này (nếu là tài khoản thanh toán của khách); gọi một lần khi mở màn. */
    public void preselect(@Nullable String accountNumber) {
        preferredAccountNumber = accountNumber == null || accountNumber.isEmpty() ? null : accountNumber;
        List<Account> checking = checkingAccounts.getValue();
        if (preferredAccountNumber != null && checking != null && !checking.isEmpty()) {
            source.setValue(preferred(checking));
        }
    }

    @NonNull
    private Account preferred(@NonNull List<Account> checking) {
        for (Account account : checking) {
            if (account.getNumber().equals(preferredAccountNumber)) {
                return account;
            }
        }
        return checking.get(0);
    }

    @NonNull
    public LiveData<List<Account>> getCheckingAccounts() {
        return checkingAccounts;
    }

    @NonNull
    public LiveData<Policy> getPolicy() {
        return policy;
    }

    @NonNull
    public LiveData<Event<String>> getLoadErrors() {
        return loadErrors;
    }

    public long getAmount() {
        return amount;
    }

    @NonNull
    public String getNote() {
        return note;
    }

    public void setAmountAndNote(long newAmount, @Nullable String newNote) {
        amount = newAmount;
        note = newNote == null ? "" : newNote.trim();
    }

    private static LocalDate today() {
        return LocalDate.now(DateUtils.VIETNAM);
    }

    /** Hạn mức ngày còn lại của tài khoản đang chọn hôm nay. */
    public long dailyRemaining() {
        Account account = source.getValue();
        return account == null ? 0 : account.getDailyRemaining(today());
    }

    /**
     * Kiểm tra số tiền với tài khoản đang chọn (không phí): trạng thái, số dư, hạn mức mỗi giao dịch và hạn mức ngày.
     * null khi chưa đủ dữ liệu (policy hoặc tài khoản chưa tải).
     */
    @Nullable
    public ValidationResult validate(long forAmount) {
        Policy p = policy.getValue();
        Account account = source.getValue();
        if (p == null || account == null) {
            return null;
        }
        return new TransferLimitRule(p).validate(account, forAmount, 0, false, today());
    }

    /** Phương thức xác thực cho số tiền này (theo BiometricRule và ngưỡng trong Policy). */
    @Nullable
    public AuthRequirement authRequirement(long forAmount) {
        Policy p = policy.getValue();
        Account account = source.getValue();
        if (p == null || account == null) {
            return null;
        }
        BiometricRule rule = new BiometricRule(p);
        boolean newDevice = user != null && devices.isNewDeviceForTransfer(user.getId());
        Set<BiometricRule.Reason> reasons = rule.reasons(forAmount, account.getEffectiveDailyUsed(today()), newDevice);
        return new AuthRequirement(reasons, rule.getPerTxnThreshold(), rule.getDailyThreshold(),
                com.example.mobilebanking.core.security.FaceIdSetting.isEnabled(user == null ? null : user.getId()));
    }

    // ---- xác thực và thực hiện ----

    /**
     * Bắt đầu một lượt xác thực mới: sinh txnId mới (idempotency key) và xóa kết quả các bước trước, trừ khi lượt trước
     * bị mất mạng (UNAVAILABLE): khi đó giữ nguyên txnId để thử lại không rút hai lần.
     */
    public void beginAuthentication() {
        Account account = source.getValue();
        requestAccountNumber = account == null ? null : account.getNumber();
        txnIds.beginAttempt();
        otpVerified = false;
        faceVerified = false;
        attempts.reset();
        faceAttempts.reset();
        lastResult.setValue(null);
    }

    @Override
    public boolean isReadyForAuthentication() {
        return user != null && requestAccountNumber != null && amount > 0 && policy.getValue() != null;
    }

    @Override
    public int fallbackDestination() {
        return R.id.withdrawFragment;
    }

    @NonNull
    @Override
    public CharSequence otpPrompt(@NonNull Context context) {
        Account account = source.getValue();
        return context.getString(R.string.withdraw_otp_prompt, Money.format(amount),
                account == null ? "" : account.getName());
    }

    /** Khuôn mặt vừa quét đã khớp kyc/{uid}: ghi nhận để sang Smart OTP (authMethod OTP_FACE). */
    @Override
    public boolean completeFaceVerification() {
        faceVerified = user != null;
        return faceVerified;
    }

    @NonNull
    @Override
    public FaceAttempts faceAttempts() {
        return faceAttempts;
    }

    /** Hết lượt quét mặt: ghi giao dịch thất bại FACE_VERIFY_FAILED (tiền chưa bị trừ). */
    @Override
    public void onFaceExhausted() {
        run(TransferFailure.FACE_VERIFY_FAILED);
    }

    @Nullable
    @Override
    public String currentTransactionId() {
        return txnIds.current();
    }

    @Override
    public int remainingOtpAttempts() {
        return attempts.remaining();
    }

    @NonNull
    @Override
    public OtpOutcome onOtpEntered(@NonNull String code) {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !isReadyForAuthentication()) {
            return OtpOutcome.WRONG;
        }
        return afterOtp(attempts.enter(otpVerifier, user.getId(), code));
    }

    @NonNull
    @Override
    public OtpOutcome onBiometricUnlocked(@NonNull byte[] secret) {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !isReadyForAuthentication()) {
            return OtpOutcome.WRONG;
        }
        return afterOtp(attempts.enterSecret(otpVerifier, user.getId(), secret));
    }

    @NonNull
    @Override
    public OtpAttempts otpAttempts() {
        return attempts;
    }

    @Override
    public boolean isFaceSufficient() {
        AuthRequirement auth = authRequirement(amount);
        return auth != null && auth.faceSufficient();
    }

    /** Khách chọn xác nhận chỉ bằng khuôn mặt (FaceID, giao dịch nhỏ): thực hiện với authMethod FACE. */
    @Override
    public void onFaceOnlyConfirmed() {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !faceVerified
                || !isFaceSufficient()) {
            return;
        }
        run(null);
    }

    private OtpOutcome afterOtp(@NonNull OtpOutcome outcome) {
        if (outcome == OtpOutcome.ACCEPTED) {
            otpVerified = true;
            run(null);
        } else if (outcome == OtpOutcome.TOO_MANY) {
            run(TransferFailure.OTP_ATTEMPTS_EXCEEDED);
        }
        return outcome;
    }

    @NonNull
    @Override
    public LiveData<Boolean> getProcessing() {
        return processing;
    }

    @NonNull
    @Override
    public LiveData<Event<Boolean>> getAuthResultEvents() {
        return resultEvents;
    }

    /** Kết quả gần nhất cho màn Thành công hoặc Thất bại. */
    @NonNull
    public LiveData<Result> getLastResult() {
        return lastResult;
    }

    /**
     * Chạy ở luồng nền sau một độ trễ ngắn giả lập mạng; {@code authFailure} khác null thì ghi nhận thất bại ở bước xác
     * thực (sai OTP quá số lần, hết lượt quét mặt) thay vì rút tiền.
     */
    private void run(@Nullable TransferFailure authFailure) {
        final Policy p = policy.getValue();
        final Account account = source.getValue();
        if (user == null || p == null || requestAccountNumber == null) {
            return;
        }
        processing.setValue(true);
        final WithdrawUseCase.Request request = new WithdrawUseCase.Request(txnIds.current(), user.getId(),
                requestAccountNumber, amount, note, otpVerified, faceVerified,
                devices.isNewDeviceForTransfer(user.getId()));
        final long forAmount = amount;
        final String accountName = account == null ? "" : account.getName();
        executor.execute(() -> {
            try {
                Thread.sleep(PROCESSING_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            PaymentResult<Void> outcome = authFailure != null ? useCase.fail(request, authFailure)
                    : useCase.execute(request, p);
            Result result = new Result(forAmount, accountName, outcome.getTransaction(),
                    outcome.isSuccess() ? null : failureOf(outcome));
            txnIds.record(result.failure);
            lastResult.postValue(result);
            processing.postValue(false);
            resultEvents.postValue(new Event<>(result.isSuccess()));
        });
    }

    @NonNull
    private static TransferFailure failureOf(@NonNull PaymentResult<Void> outcome) {
        return outcome.getFailure() == null ? TransferFailure.SYSTEM_ERROR : outcome.getFailure();
    }
}
