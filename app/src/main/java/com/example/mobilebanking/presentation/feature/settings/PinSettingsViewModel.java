package com.example.mobilebanking.presentation.feature.settings;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.rules.PinPolicy;
import com.example.mobilebanking.domain.service.face.FaceAttempts;
import com.example.mobilebanking.domain.usecase.security.SmartOtpManager;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.Event;
import com.example.mobilebanking.presentation.feature.auth.step.AuthStepHost;
import com.example.mobilebanking.presentation.feature.auth.step.OtpAttempts;

/**
 * Đổi PIN Smart OTP (nhập PIN cũ rồi PIN mới) và đặt lại PIN khi quên (xác thực khuôn mặt đã đăng ký rồi PIN mới), gắn
 * với tab_profile. Đồng thời là {@link AuthStepHost} cho màn quét mặt dùng chung ở luồng quên PIN: màn quét không biết gì
 * về PIN, chỉ báo "khớp" hoặc "hết lượt". Đặt lại PIN chỉ được chạy sau khi khuôn mặt khớp ({@link #isFaceVerified()}).
 */
public class PinSettingsViewModel extends ViewModel implements AuthStepHost {

    /** Kết quả lưu PIN mới. */
    public enum SaveResult { OK, WRONG_OLD_PIN, LOCKED, NOT_ACTIVE, WEAK_PIN, BIRTH_DATE_PIN, SAME_AS_OLD, NOT_VERIFIED,
        MISMATCH, ERROR }

    private final AuthRepository auth;
    private final CustomerRepository customers;
    private final SmartOtpManager manager;
    private final User user;
    private final FaceAttempts faceAttempts = new FaceAttempts();
    private final OtpAttempts otpAttempts = new OtpAttempts();
    private final MutableLiveData<Boolean> processing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> authResults = new MutableLiveData<>();
    private final MutableLiveData<Event<SaveResult>> saveEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<SaveResult>> oldPinEvents = new MutableLiveData<>();

    @Nullable
    private String oldPin;
    private boolean faceVerified;

    public PinSettingsViewModel(@NonNull AuthRepository auth, @NonNull CustomerRepository customers,
                                @NonNull SmartOtpManager manager) {
        this.auth = auth;
        this.customers = customers;
        this.manager = manager;
        this.user = auth.getCurrentUser();
    }

    public boolean isActive() {
        return user != null && manager.isActive(user.getId());
    }

    public boolean isFaceVerified() {
        return faceVerified;
    }

    /** Bắt đầu một lượt mới (vào màn Smart OTP): quên PIN cũ và kết quả quét mặt trước đó. */
    public void reset() {
        oldPin = null;
        faceVerified = false;
        faceAttempts.reset();
    }

    @NonNull
    public LiveData<Event<SaveResult>> getSaveEvents() {
        return saveEvents;
    }

    @NonNull
    public LiveData<Event<SaveResult>> getOldPinEvents() {
        return oldPinEvents;
    }

    /** Kiểm PIN cũ (đếm sai như mọi lần mở khóa). OK thì giữ trong bộ nhớ để dùng ở bước đặt PIN mới. */
    public void checkOldPin(@NonNull String pin) {
        if (user == null) {
            oldPinEvents.setValue(new Event<>(SaveResult.ERROR));
            return;
        }
        Background.run(() -> {
            if (!manager.isActive(user.getId())) {
                return SaveResult.NOT_ACTIVE;
            }
            com.example.mobilebanking.domain.port.OtpCheck check = manager.authorizeWithPin(user.getId(), pin);
            if (check.isOk()) {
                return SaveResult.OK;
            }
            return check.isBlocked() ? SaveResult.LOCKED : SaveResult.WRONG_OLD_PIN;
        }, result -> {
            if (result == SaveResult.OK) {
                oldPin = pin;
            }
            oldPinEvents.setValue(new Event<>(result));
        }, e -> oldPinEvents.setValue(new Event<>(SaveResult.ERROR)));
    }

    /**
     * Lưu PIN mới. {@code reset} true là đặt lại sau khi quên (bắt buộc đã quét mặt khớp); false là đổi PIN (cần PIN cũ
     * đã kiểm ở {@link #checkOldPin}). Kiểm luật PIN trước, rồi mới ghi.
     */
    public void save(@NonNull String newPin, @NonNull String confirmPin, boolean reset) {
        SaveResult early = validateNew(newPin, confirmPin);
        if (early != null) {
            saveEvents.setValue(new Event<>(early));
            return;
        }
        if (user == null || (reset ? !faceVerified : oldPin == null)) {
            saveEvents.setValue(new Event<>(SaveResult.NOT_VERIFIED));
            return;
        }
        final String old = oldPin;
        Background.run(() -> {
            if (reset) {
                return manager.activate(user.getId(), newPin) ? SaveResult.OK : SaveResult.WEAK_PIN;
            }
            switch (manager.changePin(user.getId(), old, newPin)) {
                case OK:
                    return SaveResult.OK;
                case WRONG_OLD_PIN:
                    return SaveResult.WRONG_OLD_PIN;
                case LOCKED:
                    return SaveResult.LOCKED;
                case NOT_ACTIVE:
                    return SaveResult.NOT_ACTIVE;
                case SAME_AS_OLD:
                    return SaveResult.SAME_AS_OLD;
                default:
                    return SaveResult.WEAK_PIN;
            }
        }, result -> {
            if (result == SaveResult.OK) {
                oldPin = null;
                faceVerified = false;
            }
            saveEvents.setValue(new Event<>(result));
        }, e -> saveEvents.setValue(new Event<>(SaveResult.ERROR)));
    }

    @Nullable
    private SaveResult validateNew(@NonNull String newPin, @NonNull String confirmPin) {
        if (PinPolicy.validate(newPin) != null) {
            return SaveResult.WEAK_PIN;
        }
        if (!newPin.equals(confirmPin)) {
            return SaveResult.MISMATCH;
        }
        Customer customer = user == null ? null : customers.findByUid(user.getId());
        if (customer != null && PinPolicy.matchesBirthDate(newPin, customer.getDateOfBirth())) {
            return SaveResult.BIRTH_DATE_PIN;
        }
        return null;
    }

    // ---- AuthStepHost: chỉ dùng cho bước quét mặt của luồng quên PIN ----

    @Override
    public boolean isReadyForAuthentication() {
        return user != null && auth.getCurrentUser() != null;
    }

    @Override
    public int fallbackDestination() {
        return R.id.smartOtpSettingsFragment;
    }

    @NonNull
    @Override
    public CharSequence otpPrompt(@NonNull Context context) {
        return "";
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
        faceVerified = false;
        authResults.postValue(new Event<>(false));
    }

    @Override
    public int remainingOtpAttempts() {
        return otpAttempts.remaining();
    }

    @NonNull
    @Override
    public OtpAttempts otpAttempts() {
        return otpAttempts;
    }

    @NonNull
    @Override
    public OtpOutcome onBiometricUnlocked(@NonNull byte[] secret) {
        return OtpOutcome.LOCKED; // luồng này không nhập Smart OTP
    }

    @NonNull
    @Override
    public OtpOutcome onOtpEntered(@NonNull String code) {
        return OtpOutcome.LOCKED;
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
