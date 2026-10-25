package com.example.mobilebanking.feature.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.rules.AuthValidator;
import com.example.mobilebanking.domain.rules.PinPolicy;
import com.example.mobilebanking.domain.rules.ValidationError;

import java.util.function.Consumer;

/**
 * ViewModel dùng chung cho cả luồng Auth (gắn với nav_graph) để giữ trạng thái giữa các màn:
 * Login -> NewDevice -> SmartOtpSetup. Kết quả tác vụ phát qua Event để chỉ xử lý một lần.
 */
public class AuthViewModel extends ViewModel {

    public enum PinStep { ENTER, CONFIRM }

    /** Trạng thái màn tạo PIN: đang ở bước nào và đã gõ bao nhiêu số. */
    public static final class PinState {
        @NonNull
        public final PinStep step;
        public final int filled;

        PinState(@NonNull PinStep step, int filled) {
            this.step = step;
            this.filled = filled;
        }
    }

    private final AuthRepository repository;

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    private final MutableLiveData<LoginFormState> loginForm = new MutableLiveData<>();
    private final MediatorLiveData<Event<Resource<LoginResult>>> loginEvents = new MediatorLiveData<>();

    private final MutableLiveData<ValidationError> forgotPhoneError = new MutableLiveData<>();
    private final MediatorLiveData<Event<Resource<Boolean>>> resetEvents = new MediatorLiveData<>();

    private final MutableLiveData<ValidationError> otpError = new MutableLiveData<>();
    private final MediatorLiveData<Event<Resource<LoginResult>>> otpEvents = new MediatorLiveData<>();
    private final MediatorLiveData<Event<Resource<Boolean>>> resendEvents = new MediatorLiveData<>();

    private final MutableLiveData<PinState> pinState = new MutableLiveData<>(new PinState(PinStep.ENTER, 0));
    private final MutableLiveData<Event<Boolean>> pinMismatch = new MutableLiveData<>();
    private final MediatorLiveData<Event<Resource<Boolean>>> pinSetupEvents = new MediatorLiveData<>();
    private final MutableLiveData<Event<PinPolicy.Error>> pinWeak = new MutableLiveData<>();

    private final StringBuilder pinBuffer = new StringBuilder();
    private String firstPin;
    private LoginResult pendingLogin;

    public AuthViewModel(@NonNull AuthRepository repository) {
        this.repository = repository;
    }

    // ---- trạng thái chung ----

    /** true khi một tác vụ đang chạy (dùng để khóa nút, hiện tiến trình). */
    public LiveData<Boolean> getLoading() {
        return loading;
    }

    private boolean isLoading() {
        return Boolean.TRUE.equals(loading.getValue());
    }

    /** Chạy tác vụ của repository, cập nhật loading và phát kết quả cuối dưới dạng Event. */
    private <T> void execute(@NonNull MediatorLiveData<Event<Resource<T>>> target,
                             @NonNull LiveData<Resource<T>> source,
                             @Nullable Consumer<Resource<T>> onDone) {
        target.addSource(source, resource -> {
            boolean running = resource.status == Resource.Status.LOADING;
            loading.setValue(running);
            if (!running) {
                target.removeSource(source);
                if (onDone != null) {
                    onDone.accept(resource);
                }
            }
            target.setValue(new Event<>(resource));
        });
    }

    // ---- Login ----

    public LiveData<LoginFormState> getLoginForm() {
        return loginForm;
    }

    public LiveData<Event<Resource<LoginResult>>> getLoginEvents() {
        return loginEvents;
    }

    public void login(@Nullable String loginId, @Nullable String password) {
        String id = AuthValidator.normalizeLoginId(loginId);
        String pass = password == null ? "" : password;
        LoginFormState form = new LoginFormState(
                AuthValidator.validateLoginId(id), AuthValidator.validatePassword(pass));
        loginForm.setValue(form);
        if (!form.isValid() || isLoading()) {
            return;
        }
        execute(loginEvents, repository.login(id, pass), resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                pendingLogin = resource.data;
            }
        });
    }

    /** Đăng nhập bằng sinh trắc học (hệ điều hành đã xác minh vân tay/khuôn mặt); kết quả qua {@link #getLoginEvents()}. */
    public void loginWithBiometric(@NonNull String loginId) {
        if (isLoading()) {
            return;
        }
        execute(loginEvents, repository.loginWithBiometric(loginId), resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                pendingLogin = resource.data;
            }
        });
    }

    /** Đã đổi mật khẩu bắt buộc xong: bước kế tiếp của đăng nhập đang chờ (thiết bị mới, Smart OTP, hoặc vào Home). */
    @Nullable
    public LoginResult onPasswordChanged() {
        if (pendingLogin != null) {
            pendingLogin = pendingLogin.afterPasswordChanged();
        }
        return pendingLogin;
    }

    /** Kết quả đăng nhập đang chờ hoàn tất các bước xác thực tiếp theo. */
    @Nullable
    public LoginResult getPendingLogin() {
        return pendingLogin;
    }

    @Nullable
    public User getCurrentUser() {
        return repository.getCurrentUser();
    }

    /** Hủy đăng nhập đang dở (nút "Không phải tôi") và xóa trạng thái các bước sau. */
    public void cancelLogin() {
        repository.logout();
        pendingLogin = null;
        otpError.setValue(null);
        resetPin();
    }

    // ---- Quên mật khẩu ----

    public LiveData<ValidationError> getForgotPhoneError() {
        return forgotPhoneError;
    }

    public LiveData<Event<Resource<Boolean>>> getResetEvents() {
        return resetEvents;
    }

    public void requestPasswordReset(@Nullable String phone) {
        String normalized = AuthValidator.normalizeLoginId(phone);
        ValidationError error = AuthValidator.validatePhone(normalized);
        forgotPhoneError.setValue(error);
        if (error != null || isLoading()) {
            return;
        }
        execute(resetEvents, repository.requestPasswordReset(normalized), null);
    }

    // ---- Thiết bị mới (OTP) ----

    public LiveData<ValidationError> getOtpError() {
        return otpError;
    }

    public LiveData<Event<Resource<LoginResult>>> getOtpEvents() {
        return otpEvents;
    }

    public LiveData<Event<Resource<Boolean>>> getResendEvents() {
        return resendEvents;
    }

    /** 3 số cuối số điện thoại để che trong nội dung "đã gửi đến số ••• ••• 567". */
    @NonNull
    public String getPendingPhoneSuffix() {
        String phone = pendingLogin == null ? null : pendingLogin.getUser().getPhone();
        if (phone == null || phone.length() < 3) {
            return "";
        }
        return phone.substring(phone.length() - 3);
    }

    public void verifyOtp(@Nullable String code) {
        ValidationError error = AuthValidator.validateOtp(code);
        otpError.setValue(error);
        if (error != null || pendingLogin == null || isLoading()) {
            return;
        }
        execute(otpEvents, repository.verifyDeviceOtp(pendingLogin.getUser().getId(), code), resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                pendingLogin = resource.data;
            }
        });
    }

    /** Thiết bị mới: vân tay đã được hệ điều hành xác minh; kế tiếp khách tạo PIN Smart OTP mới. */
    public void verifyDeviceBiometric() {
        if (pendingLogin == null || isLoading()) {
            return;
        }
        execute(otpEvents, repository.verifyDeviceBiometric(pendingLogin.getUser().getId()), resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                pendingLogin = resource.data;
            }
        });
    }

    public void resendOtp() {
        if (pendingLogin == null || isLoading()) {
            return;
        }
        execute(resendEvents, repository.requestDeviceOtp(pendingLogin.getUser().getId()), null);
    }

    // ---- Smart OTP: tạo PIN 6 số, nhập hai lần phải khớp ----

    public LiveData<PinState> getPinState() {
        return pinState;
    }

    /** Phát khi PIN nhập lần hai không khớp lần một (màn quay lại bước nhập đầu). */
    public LiveData<Event<Boolean>> getPinMismatch() {
        return pinMismatch;
    }

    public LiveData<Event<Resource<Boolean>>> getPinSetupEvents() {
        return pinSetupEvents;
    }

    /** Phát khi PIN vừa nhập quá yếu (toàn số giống nhau, dãy liên tiếp): màn quay lại bước nhập đầu và báo lý do. */
    public LiveData<Event<PinPolicy.Error>> getPinWeak() {
        return pinWeak;
    }

    public void onPinDigit(int digit) {
        if (isLoading() || pinBuffer.length() >= AuthValidator.PIN_LENGTH) {
            return;
        }
        pinBuffer.append(digit);
        PinStep step = currentPinStep();
        pinState.setValue(new PinState(step, pinBuffer.length()));
        if (pinBuffer.length() == AuthValidator.PIN_LENGTH) {
            onPinCompleted(step);
        }
    }

    public void onPinDelete() {
        if (isLoading() || pinBuffer.length() == 0) {
            return;
        }
        pinBuffer.deleteCharAt(pinBuffer.length() - 1);
        pinState.setValue(new PinState(currentPinStep(), pinBuffer.length()));
    }

    /** Đưa màn tạo PIN về trạng thái ban đầu (bước nhập đầu, chưa gõ số nào). */
    public void resetPin() {
        pinBuffer.setLength(0);
        firstPin = null;
        pinState.setValue(new PinState(PinStep.ENTER, 0));
    }

    private PinStep currentPinStep() {
        return firstPin == null ? PinStep.ENTER : PinStep.CONFIRM;
    }

    private void onPinCompleted(PinStep step) {
        String pin = pinBuffer.toString();
        if (step == PinStep.ENTER) {
            PinPolicy.Error weak = PinPolicy.validate(pin);
            if (weak != null) {
                resetPin();
                pinWeak.setValue(new Event<>(weak));
                return;
            }
            firstPin = pin;
            pinBuffer.setLength(0);
            pinState.setValue(new PinState(PinStep.CONFIRM, 0));
            return;
        }
        if (!pin.equals(firstPin)) {
            resetPin();
            pinMismatch.setValue(new Event<>(true));
            return;
        }
        if (pendingLogin == null) {
            resetPin();
            return;
        }
        execute(pinSetupEvents, repository.setupSmartOtp(pendingLogin.getUser().getId(), pin), resource -> {
            pinBuffer.setLength(0);
            if (resource.status == Resource.Status.ERROR) {
                firstPin = null;
                pinState.setValue(new PinState(PinStep.ENTER, 0));
            }
        });
    }
}
