package com.example.mobilebanking.presentation.identity.profile;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.domain.rules.identity.FaceAttempts;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.identity.AuthRepository;
import com.example.mobilebanking.domain.repository.officer.CustomerRepository;
import com.example.mobilebanking.domain.repository.identity.OtpVerifier;
import com.example.mobilebanking.domain.usecase.identity.SelfEditProfileUseCase;
import com.example.mobilebanking.presentation.identity.auth.AuthStepHost;
import com.example.mobilebanking.presentation.identity.auth.OtpAttempts;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Host xác thực cho việc khách tự sửa email và địa chỉ, gắn với tab_profile. Dùng chung màn Smart OTP qua
 * {@link AuthStepHost}; hồ sơ chỉ đổi sau khi mã đúng, qua {@link SelfEditProfileUseCase} (có audit và thông báo).
 * Việc này chỉ cần Smart OTP, không quét mặt.
 */
public class SelfEditViewModel extends ViewModel implements AuthStepHost {

    private static final long PROCESSING_DELAY_MS = 600;

    private final CustomerRepository customers;
    private final OtpVerifier otpVerifier;
    private final SelfEditProfileUseCase useCase;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final User user;

    private final MutableLiveData<Boolean> processing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> authResults = new MutableLiveData<>();
    private final MutableLiveData<Event<SelfEditProfileUseCase.Error>> failures = new MutableLiveData<>();
    private final OtpAttempts attempts = new OtpAttempts();
    private final FaceAttempts faceAttempts = new FaceAttempts();

    private String email;
    private String address;

    public SelfEditViewModel(@NonNull AuthRepository auth, @NonNull CustomerRepository customers,
                             @NonNull OtpVerifier otpVerifier, @NonNull SelfEditProfileUseCase useCase) {
        this.customers = customers;
        this.otpVerifier = otpVerifier;
        this.useCase = useCase;
        this.user = auth.getCurrentUser();
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
    }

    @Nullable
    public User getUser() {
        return user;
    }

    /** Hồ sơ hiện tại của khách để điền sẵn form; null nếu chưa có. */
    @Nullable
    public Customer currentCustomer() {
        return user == null ? null : customers.findByUid(user.getId());
    }

    /** Chuẩn bị lưu (đã kiểm tra hợp lệ ở màn hình); cần Smart OTP trước khi áp dụng. */
    public void prepare(@NonNull String newEmail, @NonNull String newAddress) {
        email = newEmail;
        address = newAddress;
        attempts.reset();
    }

    /** Email đang chờ xác thực (null nếu chưa lưu lần nào), để điền lại form khi quay về từ Smart OTP thất bại. */
    @Nullable
    public String pendingEmail() {
        return email;
    }

    @Nullable
    public String pendingAddress() {
        return address;
    }

    /** Lý do thất bại (sau khi quay lại màn sửa), phát một lần. */
    @NonNull
    public LiveData<Event<SelfEditProfileUseCase.Error>> getFailures() {
        return failures;
    }

    @Override
    public boolean isReadyForAuthentication() {
        return email != null && address != null && user != null;
    }

    @Override
    public int fallbackDestination() {
        return R.id.profileFragment;
    }

    @NonNull
    @Override
    public CharSequence otpPrompt(@NonNull Context context) {
        return context.getString(R.string.pe_otp_prompt);
    }

    @Override
    public boolean completeFaceVerification() {
        return false; // chỉ cần Smart OTP
    }

    @NonNull
    @Override
    public FaceAttempts faceAttempts() {
        return faceAttempts;
    }

    @Override
    public void onFaceExhausted() {
        // chỉ cần Smart OTP, không bao giờ quét mặt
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
        final User actor = user;
        final String newEmail = email;
        final String newAddress = address;
        executor.execute(() -> {
            try {
                Thread.sleep(PROCESSING_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            SelfEditProfileUseCase.Result result = useCase.execute(actor, newEmail, newAddress, otpOk);
            processing.postValue(false);
            if (!result.isSuccess()) {
                failures.postValue(new Event<>(result.getError()));
            }
            authResults.postValue(new Event<>(result.isSuccess()));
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
}
