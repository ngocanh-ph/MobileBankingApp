package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.rules.AuthValidator;
import com.example.mobilebanking.domain.rules.SecretHasher;
import com.example.mobilebanking.domain.security.PinStore;

import java.time.Clock;
import java.util.Collections;

/**
 * Quản lý Smart OTP mức mock: kích hoạt (tạo PIN ở màn thiết lập), kiểm PIN khi xác nhận giao dịch, đổi PIN (PIN cũ phải
 * đúng với PIN đã tạo), hủy kích hoạt kèm xác nhận. PIN chỉ lưu dạng băm có salt. Hủy kích hoạt cũng là "đặt lại": lần
 * đăng nhập sau khách phải thiết lập PIN mới. Mã TOTP thật và khóa trong Keystore là việc của backlog.
 */
public final class SmartOtpManager {

    public enum ChangeResult { OK, NOT_ACTIVE, WRONG_OLD_PIN, INVALID_NEW_PIN, SAME_AS_OLD }

    public enum DeactivateResult { OK, NOT_ACTIVE, CONFIRMATION_REQUIRED }

    private final PinStore store;
    private final AuditTrail audit;

    public SmartOtpManager(@NonNull PinStore store, @NonNull AuditLogRepository auditLog, @NonNull Clock clock) {
        this.store = store;
        this.audit = new AuditTrail(auditLog, clock);
    }

    public boolean isActive(@NonNull String userId) {
        return store.get(userId) != null;
    }

    /** Tạo PIN lần đầu (hoặc sau khi hủy kích hoạt); false nếu PIN không gồm đúng 6 chữ số. */
    public boolean activate(@NonNull String userId, @NonNull String pin) {
        if (AuthValidator.validatePin(pin) != null) {
            return false;
        }
        store.put(userId, SecretHasher.hash(pin));
        return true;
    }

    public boolean verifyPin(@NonNull String userId, @NonNull String pin) {
        return SecretHasher.matches(pin, store.get(userId));
    }

    @NonNull
    public ChangeResult changePin(@NonNull String userId, @NonNull String oldPin, @NonNull String newPin) {
        if (!isActive(userId)) {
            return ChangeResult.NOT_ACTIVE;
        }
        if (!verifyPin(userId, oldPin)) {
            return ChangeResult.WRONG_OLD_PIN;
        }
        if (AuthValidator.validatePin(newPin) != null) {
            return ChangeResult.INVALID_NEW_PIN;
        }
        if (oldPin.equals(newPin)) {
            return ChangeResult.SAME_AS_OLD;
        }
        store.put(userId, SecretHasher.hash(newPin));
        audit.record(userId, AuditAction.CHANGE_SMART_OTP_PIN, userId, Collections.<String, String>emptyMap(),
                Collections.singletonMap("pinChanged", "true"));
        return ChangeResult.OK;
    }

    /** Hủy kích hoạt Smart OTP; {@code confirmed} là khách đã xác nhận (nhập lại mật khẩu đăng nhập ở màn hình). */
    @NonNull
    public DeactivateResult deactivate(@NonNull String userId, boolean confirmed) {
        if (!isActive(userId)) {
            return DeactivateResult.NOT_ACTIVE;
        }
        if (!confirmed) {
            return DeactivateResult.CONFIRMATION_REQUIRED;
        }
        store.clear(userId);
        audit.record(userId, AuditAction.DEACTIVATE_SMART_OTP, userId,
                Collections.singletonMap("active", "true"), Collections.singletonMap("active", "false"));
        return DeactivateResult.OK;
    }
}
