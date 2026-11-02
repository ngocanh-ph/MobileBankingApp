package com.example.mobilebanking.domain.usecase.identity;

import com.example.mobilebanking.domain.repository.identity.DeviceRepository;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;
import com.example.mobilebanking.domain.repository.officer.CustomerRepository;
import com.example.mobilebanking.domain.repository.banking.SecurityNotifier;
import com.example.mobilebanking.domain.rules.officer.CustomerValidator;
import com.example.mobilebanking.domain.rules.identity.RoleGuard;
import com.example.mobilebanking.domain.rules.identity.ValidationError;

import java.time.Clock;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Màn "Sửa thông tin khách" của cán bộ (đề bài: dữ liệu cá nhân chỉ Officer được sửa, khách chỉ đọc). Chỉ đổi số điện
 * thoại, email và địa chỉ; họ tên, CCCD, ngày sinh khớp eKYC nên khóa. Bắt buộc có lý do. Mỗi lần sửa ghi audit log
 * EDIT_CUSTOMER (actor là cán bộ, target là khách) với giá trị trước và sau của các trường đổi, kèm lý do ở "after".
 * Hàm {@link #execute} cố ý không nhận tham số nào khác, và khách KHÔNG gọi use case này.
 */
public final class UpdateProfileUseCase {

    /** Các trường cán bộ được sửa qua use case này. */
    public enum EditableField { PHONE, EMAIL, ADDRESS }

    public static final List<EditableField> EDITABLE_FIELDS = Collections.unmodifiableList(
            Arrays.asList(EditableField.PHONE, EditableField.EMAIL, EditableField.ADDRESS));

    public static final int MAX_REASON_LENGTH = 200;

    public enum Error {
        FORBIDDEN, NOT_FOUND, INVALID_PHONE, DUPLICATE_PHONE, INVALID_EMAIL, INVALID_ADDRESS, REASON_REQUIRED,
        REASON_TOO_LONG, NO_CHANGE, SERVICE_UNAVAILABLE
    }

    /** Kết quả: hồ sơ mới hoặc lỗi. */
    public static final class Result {
        private final Customer customer;
        private final Error error;
        private final ValidationError detail;

        public Result(@Nullable Customer customer, @Nullable Error error, @Nullable ValidationError detail) {
            this.customer = customer;
            this.error = error;
            this.detail = detail;
        }

        public boolean isSuccess() {
            return customer != null;
        }

        @Nullable
        public Customer getCustomer() {
            return customer;
        }

        @Nullable
        public Error getError() {
            return error;
        }

        @Nullable
        public ValidationError getDetail() {
            return detail;
        }
    }

    private final CustomerRepository customers;
    private final AuditTrail audit;
    private final DeviceRepository devices;
    private final SecurityNotifier notifier;

    public UpdateProfileUseCase(@NonNull CustomerRepository customers, @NonNull AuditLogRepository auditLog,
                                @NonNull Clock clock) {
        this(customers, auditLog, clock, null, SecurityNotifier.NONE);
    }

    /** Đổi số điện thoại thì thu hồi tin cậy mọi thiết bị của khách và gửi SECURITY_ALERT (xác thực lại ở lần đăng nhập sau). */
    public UpdateProfileUseCase(@NonNull CustomerRepository customers, @NonNull AuditLogRepository auditLog,
                                @NonNull Clock clock, @Nullable DeviceRepository devices,
                                @NonNull SecurityNotifier notifier) {
        this.customers = customers;
        this.audit = new AuditTrail(auditLog, clock);
        this.devices = devices;
        this.notifier = notifier;
    }

    @NonNull
    public Result execute(@NonNull User officer, @NonNull String customerUid, @Nullable String newPhone,
                          @Nullable String newEmail, @Nullable String newAddress, @Nullable String reason) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return new Result(null, Error.FORBIDDEN, null);
        }
        Customer current = customers.findByUid(customerUid);
        if (current == null) {
            return new Result(null, Error.NOT_FOUND, null);
        }
        String cleanReason = CustomerValidator.normalizeName(reason == null ? "" : reason);
        if (cleanReason.isEmpty()) {
            return new Result(null, Error.REASON_REQUIRED, ValidationError.EMPTY);
        }
        if (cleanReason.length() > MAX_REASON_LENGTH) {
            return new Result(null, Error.REASON_TOO_LONG, ValidationError.OUT_OF_RANGE);
        }
        ValidationError phoneError = CustomerValidator.validatePhone(newPhone);
        if (phoneError != null) {
            return new Result(null, Error.INVALID_PHONE, phoneError);
        }
        ValidationError emailError = CustomerValidator.validateEmail(newEmail);
        if (emailError != null) {
            return new Result(null, Error.INVALID_EMAIL, emailError);
        }
        ValidationError addressError = CustomerValidator.validateAddress(newAddress);
        if (addressError != null) {
            return new Result(null, Error.INVALID_ADDRESS, addressError);
        }
        String phone = CustomerValidator.normalizeDigits(newPhone);
        String email = newEmail == null ? "" : newEmail.trim();
        String address = CustomerValidator.normalizeName(newAddress == null ? "" : newAddress);

        boolean phoneChanged = !phone.equals(current.getPhone());
        boolean emailChanged = !email.equals(current.getEmail());
        boolean addressChanged = !address.equals(current.getAddress());
        if (!phoneChanged && !emailChanged && !addressChanged) {
            return new Result(null, Error.NO_CHANGE, null);
        }
        if (phoneChanged) {
            Customer owner = customers.findByPhone(phone);
            if (owner != null && !owner.getUid().equals(customerUid)) {
                return new Result(null, Error.DUPLICATE_PHONE, null);
            }
        }
        if (!customers.updateContact(customerUid, phone, email, address)) {
            return new Result(null, Error.NOT_FOUND, null);
        }
        Map<String, String> before = new LinkedHashMap<>();
        Map<String, String> after = new LinkedHashMap<>();
        if (phoneChanged) {
            before.put("phone", current.getPhone());
            after.put("phone", phone);
        }
        if (emailChanged) {
            before.put("email", current.getEmail());
            after.put("email", email);
        }
        if (addressChanged) {
            before.put("address", current.getAddress());
            after.put("address", address);
        }
        after.put("reason", cleanReason);
        audit.record(officer.getId(), AuditAction.EDIT_CUSTOMER, customerUid, before, after);
        if (phoneChanged) {
            revokeTrust(customerUid);
        }
        return new Result(current.withContact(phone, email, address), null, null);
    }

    /** Lỗi ở bước thu hồi không làm hỏng việc đã sửa hồ sơ: chỉ bỏ qua và để thiết bị cũ tự hết hạn khi khách xóa. */
    private void revokeTrust(@NonNull String customerUid) {
        try {
            if (devices != null) {
                devices.revokeAllTrust(customerUid);
            }
            notifier.alert(customerUid, "Số điện thoại đã thay đổi",
                    "Cán bộ vừa cập nhật số điện thoại của bạn. Mọi thiết bị cần xác thực lại ở lần đăng nhập sau.");
        } catch (RuntimeException ignored) {
            // không chặn luồng chính
        }
    }
}
