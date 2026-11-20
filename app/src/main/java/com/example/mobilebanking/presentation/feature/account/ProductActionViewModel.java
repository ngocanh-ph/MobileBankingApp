package com.example.mobilebanking.presentation.feature.account;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.port.OtpVerifier;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.service.face.FaceAttempts;
import com.example.mobilebanking.domain.service.transaction.RetryableTxnId;
import com.example.mobilebanking.domain.usecase.account.OpenSavingUseCase;
import com.example.mobilebanking.domain.usecase.account.SettleMaturedSavingUseCase;
import com.example.mobilebanking.domain.usecase.loan.LoanRepaymentUseCase;
import com.example.mobilebanking.presentation.common.util.Event;
import com.example.mobilebanking.presentation.feature.auth.step.AuthRequirement;
import com.example.mobilebanking.presentation.feature.auth.step.AuthStepHost;
import com.example.mobilebanking.presentation.feature.auth.step.OtpAttempts;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hành động tiền trên sản phẩm của khách: trả nợ kỳ này và tất toán sổ tiết kiệm trước hạn. Cài {@link AuthStepHost}
 * nên dùng chung màn khuôn mặt và Smart OTP với chuyển tiền. Gắn với saving_graph và loan_graph. Mọi dòng tiền đi qua
 * {@link LoanRepaymentUseCase} (TransactionService.pay) và {@link SettleMaturedSavingUseCase} (TransactionService.credit);
 * lớp này chỉ giữ trạng thái xác thực và kết quả.
 */
public class ProductActionViewModel extends ViewModel implements AuthStepHost {

    private static final long PROCESSING_DELAY_MS = 700;

    /** Việc đang làm. */
    public enum Kind { REPAY, EARLY_SETTLE, PARTIAL_WITHDRAW, OPEN_SAVING }

    /** Kết quả cuối để màn kết quả hiển thị (giữ qua xoay màn hình). */
    public static final class Result {
        public final Kind kind;
        @Nullable
        public final Transaction transaction;
        @Nullable
        public final TransferFailure failure;
        /** Số sổ tiết kiệm vừa mở (chỉ có khi kind là OPEN_SAVING và thành công). */
        @Nullable
        public final String openedNumber;

        Result(@NonNull Kind kind, @Nullable Transaction transaction, @Nullable TransferFailure failure) {
            this(kind, transaction, failure, null);
        }

        Result(@NonNull Kind kind, @Nullable Transaction transaction, @Nullable TransferFailure failure,
               @Nullable String openedNumber) {
            this.kind = kind;
            this.transaction = transaction;
            this.failure = failure;
            this.openedNumber = openedNumber;
        }

        public boolean isSuccess() {
            return failure == null;
        }
    }

    private final AuthRepository auth;
    private final AccountRepository accounts;
    private final TransferDeviceRepository devices;
    private final LoanRepaymentUseCase loans;
    private final SettleMaturedSavingUseCase savings;
    private final OpenSavingUseCase openSaving;
    private final OtpVerifier otpVerifier;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final User user;

    private final MutableLiveData<Policy> policy = new MutableLiveData<>();
    private final LiveData<Resource<Policy>> policySource;
    private final Observer<Resource<Policy>> policyObserver;

    private final MutableLiveData<Boolean> processing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> resultEvents = new MutableLiveData<>();
    private final MutableLiveData<Result> lastResult = new MutableLiveData<>();

    private Kind kind;
    private String accountNumber;
    private int installmentNo;
    private long amount;
    private long dueAmount;
    private long withdrawPrincipal;
    private int termMonths;
    private final RetryableTxnId txnIds = new RetryableTxnId();
    private boolean otpVerified;
    private boolean faceVerified;
    private final OtpAttempts attempts = new OtpAttempts();
    private final FaceAttempts faceAttempts = new FaceAttempts();

    public ProductActionViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                                  @NonNull PolicyRepository policyRepository, @NonNull TransferDeviceRepository devices,
                                  @NonNull LoanRepaymentUseCase loans, @NonNull SettleMaturedSavingUseCase savings,
                                  @NonNull OpenSavingUseCase openSaving, @NonNull OtpVerifier otpVerifier) {
        this.auth = auth;
        this.accounts = accounts;
        this.devices = devices;
        this.loans = loans;
        this.savings = savings;
        this.openSaving = openSaving;
        this.otpVerifier = otpVerifier;
        this.user = auth.getCurrentUser();
        policySource = policyRepository.getPolicy();
        policyObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                policy.setValue(resource.data);
            }
        };
        policySource.observeForever(policyObserver);
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
        policySource.removeObserver(policyObserver);
    }

    // ---- Chuẩn bị ----

    /** Chuẩn bị trả kỳ chưa trả sớm nhất của khoản vay; false nếu không còn kỳ nào hoặc không tìm thấy khoản vay. */
    public boolean prepareRepayment(@NonNull String loanNumber) {
        Account loan = accounts.findAccountNow(loanNumber);
        Installment next = loans.findNextUnpaid(loanNumber);
        if (loan == null || loan.getType() != AccountType.MORTGAGE || next == null) {
            return false;
        }
        kind = Kind.REPAY;
        accountNumber = loanNumber;
        installmentNo = next.getNo();
        amount = next.getTotal();
        dueAmount = next.getTotal();
        return true;
    }

    /** Chuẩn bị tất toán trước hạn; false nếu sổ không hợp lệ hoặc đã tất toán. Trả về số tiền sẽ nhận qua {@link #getAmount()}. */
    public boolean prepareEarlySettlement(@NonNull String savingNumber) {
        Account saving = accounts.findAccountNow(savingNumber);
        Policy current = policy.getValue();
        if (saving == null || saving.getType() != AccountType.SAVING || saving.isSettled() || current == null) {
            return false;
        }
        kind = Kind.EARLY_SETTLE;
        accountNumber = savingNumber;
        amount = saving.getBalance() + savings.previewEarlyInterest(saving, current);
        dueAmount = amount;
        return true;
    }

    /**
     * Chuẩn bị rút một phần: số rút phải dương và nhỏ hơn gốc. Trả về số tiền sẽ nhận (gốc rút + lãi không kỳ hạn)
     * qua {@link #getAmount()}; false nếu không hợp lệ.
     */
    public boolean preparePartialWithdrawal(@NonNull String savingNumber, long withdrawAmount) {
        Account saving = accounts.findAccountNow(savingNumber);
        Policy current = policy.getValue();
        if (saving == null || saving.getType() != AccountType.SAVING || saving.isSettled() || current == null
                || withdrawAmount <= 0 || withdrawAmount >= saving.getBalance()
                || !com.example.mobilebanking.domain.rules.SavingInterestRule.leavesEnoughPrincipal(saving.getBalance(),
                        withdrawAmount)) {
            return false;
        }
        kind = Kind.PARTIAL_WITHDRAW;
        accountNumber = savingNumber;
        withdrawPrincipal = withdrawAmount;
        amount = withdrawAmount + savings.previewPartialInterest(saving, withdrawAmount, current);
        dueAmount = amount;
        return true;
    }

    /**
     * Chuẩn bị mở sổ tiết kiệm từ tài khoản thanh toán {@code sourceNumber}: số tiền tối thiểu, kỳ hạn có lãi suất và
     * đủ số dư. Số tài khoản nguồn lưu ở {@code accountNumber} để dùng chung các bước xác thực.
     */
    public boolean prepareOpenSaving(@NonNull String sourceNumber, long depositAmount, int term) {
        Account source = accounts.findAccountNow(sourceNumber);
        Policy current = policy.getValue();
        if (source == null || source.getType() != AccountType.CHECKING || current == null || user == null
                || !source.getOwnerUid().equals(user.getId())
                || depositAmount < com.example.mobilebanking.domain.rules.SavingInterestRule.MIN_DEPOSIT
                || depositAmount > source.getBalance() || term <= 0) {
            return false;
        }
        kind = Kind.OPEN_SAVING;
        accountNumber = sourceNumber;
        termMonths = term;
        amount = depositAmount;
        dueAmount = depositAmount;
        return true;
    }

    public long getAmount() {
        return amount;
    }

    @Nullable
    public Kind getKind() {
        return kind;
    }

    /** Phương thức xác thực cho việc đang chuẩn bị (theo BiometricRule và ngưỡng trong Policy). */
    @Nullable
    public AuthRequirement authRequirement() {
        Policy p = policy.getValue();
        if (p == null || kind == null || accountNumber == null || user == null) {
            return null;
        }
        boolean newDevice = devices.isNewDeviceForTransfer(user.getId());
        BiometricRule rule = new BiometricRule(p);
        // FaceID thay Smart OTP chỉ áp cho trả nợ; tất toán sổ (số tiền thường lớn, giữ Smart OTP) không dùng FaceID
        boolean faceId = kind == Kind.REPAY
                && com.example.mobilebanking.presentation.feature.face.FaceIdSetting.isEnabled(user.getId());
        Set<BiometricRule.Reason> reasons;
        Account account = accounts.findAccountNow(accountNumber);
        if (kind == Kind.REPAY && account != null) {
            reasons = loans.authReasons(account, amount, p, newDevice);
        } else if (kind == Kind.OPEN_SAVING && account != null) {
            // Mở sổ trừ tiền tài khoản thanh toán: xác thực như một giao dịch chuyển đi (ngưỡng mỗi lần, ngày, thiết bị)
            reasons = openSaving.authReasons(account, amount, p, newDevice);
        } else if (kind == Kind.PARTIAL_WITHDRAW) {
            // Rút một phần: tiền về tài khoản của chính khách; trên ngưỡng mỗi lần thì cần thêm khuôn mặt (Figma V3)
            reasons = new BiometricRule(p).reasons(withdrawPrincipal, 0, false);
        } else {
            // Tất toán tiết kiệm: tiền về tài khoản của chính khách, chỉ cần Smart OTP
            reasons = java.util.Collections.emptySet();
        }
        return new AuthRequirement(reasons, rule.getPerTxnThreshold(), rule.getDailyThreshold(), faceId);
    }

    /** Bắt đầu một lượt xác thực mới: sinh txnId mới (giữ nguyên nếu lượt trước bị UNAVAILABLE) và xóa kết quả. */
    public void beginAuthentication() {
        txnIds.beginAttempt();
        otpVerified = false;
        faceVerified = false;
        attempts.reset();
        faceAttempts.reset();
        lastResult.setValue(null);
    }

    // ---- AuthStepHost ----

    @Override
    public boolean isReadyForAuthentication() {
        return kind != null && accountNumber != null && user != null && policy.getValue() != null;
    }

    @Override
    public int fallbackDestination() {
        return kind == Kind.REPAY ? R.id.loanDetailFragment
                : kind == Kind.OPEN_SAVING ? R.id.openSavingFragment : R.id.savingDetailFragment;
    }

    @NonNull
    @Override
    public CharSequence otpPrompt(@NonNull Context context) {
        if (kind == Kind.OPEN_SAVING) {
            return context.getString(R.string.product_otp_open, termMonths, Money.format(amount));
        }
        if (kind == Kind.PARTIAL_WITHDRAW) {
            Account saving = accounts.findAccountNow(accountNumber);
            return context.getString(R.string.product_otp_partial, saving == null ? "" : saving.getName(),
                    Money.format(withdrawPrincipal));
        }
        if (kind == Kind.EARLY_SETTLE) {
            Account saving = accounts.findAccountNow(accountNumber);
            return context.getString(R.string.product_otp_early, saving == null ? "" : saving.getName(),
                    Money.format(amount));
        }
        return context.getString(R.string.product_otp_repay, installmentNo, Money.format(dueAmount));
    }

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
        AuthRequirement auth = authRequirement();
        return auth != null && auth.faceSufficient();
    }

    /** Khách chọn xác nhận chỉ bằng khuôn mặt (FaceID, giao dịch nhỏ): thực hiện với authMethod FACE. */
    @Override
    public void onFaceOnlyConfirmed() {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !isReadyForAuthentication() || !faceVerified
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

    @NonNull
    public LiveData<Result> getLastResult() {
        return lastResult;
    }

    // ---- Thực hiện ----

    /** Chạy ở luồng nền sau một độ trễ ngắn giả lập mạng; {@code authFailure} khác null thì ghi nhận thất bại ở bước xác thực (sai OTP quá số lần, sai mặt hết lượt). */
    private void run(@Nullable TransferFailure authFailure) {
        processing.setValue(true);
        final Kind runKind = kind;
        final String number = accountNumber;
        final int no = installmentNo;
        final int term = termMonths;
        final long withdrawAmount = withdrawPrincipal;
        final long openAmount = amount;
        final String id = txnIds.current();
        final boolean otp = otpVerified;
        final boolean face = faceVerified;
        final Policy p = policy.getValue();
        final String uid = user.getId();
        final boolean newDevice = devices.isNewDeviceForTransfer(uid);
        executor.execute(() -> {
            sleep(PROCESSING_DELAY_MS);
            Result result;
            if (runKind == Kind.OPEN_SAVING) {
                OpenSavingUseCase.Request request = new OpenSavingUseCase.Request(id, uid, number, openAmount, term,
                        otp, face, newDevice);
                OpenSavingUseCase.Outcome outcome = authFailure != null
                        ? openSaving.fail(request, authFailure) : openSaving.execute(request, p);
                result = new Result(runKind, outcome.getTransaction(), outcome.getFailure(),
                        outcome.getSavingNumber());
            } else if (runKind == Kind.REPAY) {
                LoanRepaymentUseCase.Request request =
                        new LoanRepaymentUseCase.Request(id, uid, number, no, otp, face, newDevice);
                LoanRepaymentUseCase.Outcome outcome = authFailure != null
                        ? loans.fail(request, authFailure) : loans.execute(request, p);
                result = new Result(runKind, outcome.getTransaction(), outcome.getFailure());
            } else if (authFailure != null) {
                result = new Result(runKind, null, authFailure);
            } else if (runKind == Kind.PARTIAL_WITHDRAW) {
                SettleMaturedSavingUseCase.EarlyResult partial =
                        savings.withdrawPartial(id, uid, number, withdrawAmount, p, otp);
                result = new Result(runKind, partial.isSuccess() ? partial.getSettlement().getTransaction() : null,
                        partial.isSuccess() ? null : partial.getError() == SettleMaturedSavingUseCase.Error.UNAVAILABLE
                                ? TransferFailure.UNAVAILABLE : TransferFailure.SYSTEM_ERROR);
            } else {
                SettleMaturedSavingUseCase.EarlyResult early = savings.settleEarly(uid, number, p, otp);
                result = new Result(runKind, early.isSuccess() ? early.getSettlement().getTransaction() : null,
                        early.isSuccess() ? null : early.getError() == SettleMaturedSavingUseCase.Error.UNAVAILABLE
                                ? TransferFailure.UNAVAILABLE : TransferFailure.SYSTEM_ERROR);
            }
            txnIds.record(result.failure);
            lastResult.postValue(result);
            processing.postValue(false);
            resultEvents.postValue(new Event<>(result.isSuccess()));
        });
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
