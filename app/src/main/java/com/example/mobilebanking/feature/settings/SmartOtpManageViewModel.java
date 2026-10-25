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
import com.example.mobilebanking.domain.security.OtpCheck;
import com.example.mobilebanking.domain.usecase.SmartOtpManager;

import java.util.Arrays;
import java.util.List;

/**
 * Quản lý Smart OTP (Figma): mã TOTP thật của thiết bị và đếm ngược 30 giây, đổi PIN, bật mở khóa bằng vân tay, hủy kích
 * hoạt kèm nhập lại mật khẩu. Secret được mã hóa trong Keystore nên màn này phải mở khóa (PIN hoặc vân tay) trước khi hiện
 * mã; secret chỉ nằm trong RAM khi màn đang mở và bị xóa khi rời màn hoặc ViewModel hủy. Mọi quy tắc ở {@link SmartOtpManager}.
 */
public class SmartOtpManageViewModel extends ViewModel {

    private final SmartOtpManager manager;
    private final CredentialStore credentials;
    private final SecurityPreferences preferences;
    private final DeviceRepository devices;
    private final String userId;
    private byte[] secret;

    public SmartOtpManageViewModel(@NonNull AuthRepository auth, @NonNull SmartOtpManager manager,
                                   @NonNull CredentialStore credentials, @NonNull SecurityPreferences preferences,
                                   @NonNull DeviceRepository devices) {
        this.manager = manager;
        this.credentials = credentials;
        this.preferences = preferences;
        this.devices = devices;
        User user = auth.getCurrentUser();
        this.userId = user == null ? "" : user.getId();
    }

    @NonNull
    public String userId() {
        return userId;
    }

    @NonNull
    public String deviceName() {
        List<Device> list = devices.getDevices(userId);
        return list.isEmpty() ? "" : list.get(0).getName();
    }

    public boolean isActive() {
        return manager.isActive(userId);
    }

    // ---- Mở khóa và mã hiện tại ----

    public synchronized boolean isUnlocked() {
        return secret != null;
    }

    /** Mở khóa bằng PIN; đúng thì giữ secret trong RAM để hiện mã. */
    @NonNull
    public synchronized OtpCheck unlockWithPin(@NonNull String pin) {
        SmartOtpManager.Unlock unlock = manager.unlockWithPin(userId, pin);
        if (unlock.getCheck().isOk() && unlock.getSecret() != null) {
            replaceSecret(unlock.getSecret());
        }
        return unlock.getCheck();
    }

    /** Vân tay đã mở khóa Keystore: kiểm secret với secret đã kích hoạt rồi giữ lại để hiện mã. */
    @NonNull
    public synchronized OtpCheck unlockWithSecret(@NonNull byte[] fromBiometric) {
        OtpCheck check = manager.authorizeWithSecret(userId, fromBiometric.clone());
        if (check.isOk()) {
            replaceSecret(fromBiometric);
        } else {
            Arrays.fill(fromBiometric, (byte) 0);
        }
        return check;
    }

    private void replaceSecret(@NonNull byte[] newSecret) {
        if (secret != null) {
            Arrays.fill(secret, (byte) 0);
        }
        secret = newSecret;
    }

    /** Xóa secret khỏi RAM (rời màn, ứng dụng xuống nền). */
    public synchronized void lock() {
        if (secret != null) {
            Arrays.fill(secret, (byte) 0);
            secret = null;
        }
    }

    /** Mã 6 số của bước 30 giây hiện tại, nhóm 3-3 ("482 913"); null nếu chưa mở khóa. */
    @Nullable
    public synchronized String currentCode() {
        if (secret == null) {
            return null;
        }
        String code = manager.currentCode(secret);
        return code.substring(0, 3) + " " + code.substring(3);
    }

    public int secondsRemaining() {
        return manager.secondsRemaining();
    }

    /** Bản sao secret để bọc bằng khóa sinh trắc (người gọi xóa sau khi dùng); null nếu chưa mở khóa. */
    @Nullable
    public synchronized byte[] secretCopy() {
        return secret == null ? null : secret.clone();
    }

    @Override
    protected void onCleared() {
        lock();
    }

    // ---- Đổi PIN, hủy kích hoạt, sinh trắc ----

    @NonNull
    public SmartOtpManager.ChangeResult changePin(@NonNull String oldPin, @NonNull String newPin) {
        return manager.changePin(userId, oldPin, newPin);
    }

    /** Chờ mạng (Firebase Auth): chỉ gọi ở luồng nền. */
    public boolean verifyPassword(@NonNull String password) {
        return credentials.verify(userId, password);
    }

    /** Hủy kích hoạt sau khi đã xác nhận bằng mật khẩu. */
    @NonNull
    public SmartOtpManager.DeactivateResult deactivate(boolean confirmed) {
        lock();
        return manager.deactivate(userId, confirmed);
    }

    public boolean isBiometricEnabled() {
        return preferences.isOtpBiometricEnabled(userId) && manager.hasBiometric(userId);
    }

    public void enableBiometric(@NonNull byte[] blob, @NonNull byte[] iv) {
        manager.storeBiometricBlob(userId, blob, iv);
        preferences.setOtpBiometricEnabled(userId, true);
    }

    public void disableBiometric() {
        manager.clearBiometric(userId);
        preferences.setOtpBiometricEnabled(userId, false);
    }
}
