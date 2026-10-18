package com.example.mobilebanking.feature.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.data.SecurityPreferences;
import com.example.mobilebanking.domain.model.Device;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.security.CredentialStore;
import com.example.mobilebanking.domain.security.TotpGenerator;
import com.example.mobilebanking.domain.usecase.SmartOtpManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.List;

/**
 * Quản lý Smart OTP (Figma): mã hiện tại và đếm ngược 30 giây (TOTP mức mock), đổi PIN, bật sinh trắc học để mở khóa,
 * hủy kích hoạt kèm nhập lại mật khẩu. Mọi quy tắc nằm ở {@link SmartOtpManager}.
 */
public class SmartOtpManageViewModel extends ViewModel {

    private final SmartOtpManager manager;
    private final CredentialStore credentials;
    private final SecurityPreferences preferences;
    private final DeviceRepository devices;
    private final Clock clock;
    private final String userId;

    public SmartOtpManageViewModel(@NonNull AuthRepository auth, @NonNull SmartOtpManager manager,
                                   @NonNull CredentialStore credentials, @NonNull SecurityPreferences preferences,
                                   @NonNull DeviceRepository devices, @NonNull Clock clock) {
        this.manager = manager;
        this.credentials = credentials;
        this.preferences = preferences;
        this.devices = devices;
        this.clock = clock;
        User user = auth.getCurrentUser();
        this.userId = user == null ? "" : user.getId();
    }

    @Nullable
    private Device currentDevice() {
        List<Device> list = devices.getDevices(userId);
        return list.isEmpty() ? null : list.get(0);
    }

    @NonNull
    public String deviceName() {
        Device device = currentDevice();
        return device == null ? "" : device.getName();
    }

    /** Mã 6 số của bước 30 giây hiện tại, nhóm 3-3 ("482 913"). */
    @NonNull
    public String currentCode() {
        Device device = currentDevice();
        String code = TotpGenerator.generate(secret(device == null ? "" : device.getId()), clock.millis() / 1000, 6);
        return code.substring(0, 3) + " " + code.substring(3);
    }

    public int secondsRemaining() {
        return TotpGenerator.secondsRemaining(clock.millis() / 1000);
    }

    private byte[] secret(@NonNull String deviceId) {
        try {
            return MessageDigest.getInstance("SHA-256").digest((userId + ":" + deviceId).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean isActive() {
        return manager.isActive(userId);
    }

    @NonNull
    public SmartOtpManager.ChangeResult changePin(@NonNull String oldPin, @NonNull String newPin) {
        return manager.changePin(userId, oldPin, newPin);
    }

    public boolean verifyPassword(@NonNull String password) {
        return credentials.verify(userId, password);
    }

    /** Hủy kích hoạt sau khi đã xác nhận bằng mật khẩu. */
    @NonNull
    public SmartOtpManager.DeactivateResult deactivate(boolean confirmed) {
        return manager.deactivate(userId, confirmed);
    }

    public boolean isBiometricEnabled() {
        return preferences.isOtpBiometricEnabled(userId);
    }

    public void setBiometricEnabled(boolean enabled) {
        preferences.setOtpBiometricEnabled(userId, enabled);
    }
}
