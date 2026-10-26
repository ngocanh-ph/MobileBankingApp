package com.example.mobilebanking.feature.settings;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.face.FaceAttempts;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.security.OtpVerifier;
import com.example.mobilebanking.domain.usecase.UpdateLimitsUseCase;
import com.example.mobilebanking.feature.authstep.OtpAttempts;
import com.example.mobilebanking.feature.authstep.AuthStepHost;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Host xác thực cho thay đổi cài đặt cần Smart OTP (hiện là đặt hạn mức giao dịch), gắn với settings_graph. Dùng chung
 * màn Smart OTP với chuyển tiền qua {@link AuthStepHost}; đổi dữ liệu chỉ xảy ra sau khi mã đúng, qua use case có audit.
 */
public class SettingsActionViewModel extends ViewModel implements AuthStepHost {

    private static final long PROCESSING_DELAY_MS = 600;

    private final OtpVerifier otpVerifier;
    private final UpdateLimitsUseCase updateLimits;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final User user;

    private final MutableLiveData<Policy> policy = new MutableLiveData<>();
    private final LiveData<Resource<Policy>> policySource;
    private final Observer<Resource<Policy>> policyObserver;
    private final MutableLiveData<Boolean> processing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> authResults = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> notice = new MutableLiveData<>();

    private String accountNumber;
    private long perTxnLimit;
    private long dailyLimit;
    private final OtpAttempts attempts = new OtpAttempts();
    private final FaceAttempts faceAttempts = new FaceAttempts();
    private String lastAccountNumber = "";

    public SettingsActionViewModel(@NonNull AuthRepository auth, @NonNull PolicyRepository policyRepository,
                                   @NonNull OtpVerifier otpVerifier, @NonNull UpdateLimitsUseCase updateLimits) {
        this.otpVerifier = otpVerifier;
        this.updateLimits = updateLimits;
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

    /** Chuẩn bị đặt hạn mức (đã kiểm tra hợp lệ ở màn hình); cần Smart OTP trước khi áp dụng. */
    public void prepareLimits(@NonNull String account, long perTxn, long daily) {
        accountNumber = account;
        lastAccountNumber = account;
        perTxnLimit = perTxn;
        dailyLimit = daily;
        attempts.reset();
    }

    /** Tài khoản đang đặt hạn mức (giữ để màn hạn mức dựng lại đúng tài khoản sau khi xác thực). */
    @NonNull
    public String getLastAccountNumber() {
        return lastAccountNumber;
    }

    /** Kết quả cuối (true là đã cập nhật) để màn hạn mức báo cho người dùng; phát một lần. */
    @NonNull
    public LiveData<Event<Boolean>> getNotice() {
        return notice;
    }

    @Override
    public boolean isReadyForAuthentication() {
        return accountNumber != null && user != null && policy.getValue() != null;
    }

    @Override
    public int fallbackDestination() {
        return R.id.transactionLimitFragment;
    }

    @NonNull
    @Override
    public CharSequence otpPrompt(@NonNull Context context) {
        return context.getString(R.string.lim_otp_prompt, Money.format(perTxnLimit), Money.format(dailyLimit));
    }

    @Override
    public boolean completeFaceVerification() {
        return false; // đặt hạn mức chỉ cần Smart OTP
    }

    @NonNull
    @Override
    public FaceAttempts faceAttempts() {
        return faceAttempts;
    }

    @Override
    public void onFaceExhausted() {
        // đặt hạn mức chỉ cần Smart OTP, không bao giờ quét mặt
    }

    @Override
    public boolean completeFingerprintVerification() {
        return false; // đặt hạn mức chỉ cần Smart OTP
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

    private OtpOutcome afterOtp(@NonNull OtpOutcome outcome) {
        if (outcome == OtpOutcome.ACCEPTED) {
            run(true);
        } else if (outcome == OtpOutcome.TOO_MANY) {
            run(false);
        }
        return outcome;
    }

    private void run(boolean otpOk) {
        processing.setValue(true);
        final String uid = user.getId();
        final String number = accountNumber;
        final long perTxn = perTxnLimit;
        final long daily = dailyLimit;
        final Policy p = policy.getValue();
        executor.execute(() -> {
            try {
                Thread.sleep(PROCESSING_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            boolean success = otpOk && updateLimits.execute(uid, number, perTxn, daily, p, true).isSuccess();
            processing.postValue(false);
            notice.postValue(new Event<>(success));
            authResults.postValue(new Event<>(success));
        });
    }

    @NonNull
    @Override
    public LiveData<Boolean> getProcessing() {
        return processing;
    }

    @NonNull
    @Override
    public LiveData<Event<Boolean>> getAuthResultEvents() {
        return authResults;
    }

    @Nullable
    public Policy getPolicy() {
        return policy.getValue();
    }
}
