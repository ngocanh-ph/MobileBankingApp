package com.example.mobilebanking.domain.usecase.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.identity.Role;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.officer.CustomerRepository;
import com.example.mobilebanking.domain.repository.banking.SecurityNotifier;
import com.example.mobilebanking.domain.rules.officer.CustomerValidator;
import com.example.mobilebanking.domain.rules.identity.ValidationError;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Khách tự sửa email và địa chỉ của chính mình (Figma: Sửa thông tin cá nhân). Số điện thoại, họ tên, CCCD, ngày sinh
 * vẫn do cán bộ ({@link UpdateProfileUseCase}); hàm {@link #execute} không có tham số nào cho các trường đó. Cần Smart OTP
 * (thiếu thì từ chối, không đổi gì). Hồ sơ và audit CUSTOMER_SELF_EDIT (before/after) được ghi cùng một lần, rồi gửi
 * thông báo cho khách.
 */
public final class SelfEditProfileUseCase {

    public enum Error { FORBIDDEN, OTP_REQUIRED, NOT_FOUND, INVALID_EMAIL, INVALID_ADDRESS, NO_CHANGE, SERVICE_UNAVAILABLE }

    /** Kết quả: hồ sơ mới hoặc lỗi (kèm chi tiết kiểm tra khi email hoặc địa chỉ sai). */
    public static final class Result {
        private final Customer customer;
        private final Error error;
        private final ValidationError detail;

        Result(@Nullable Customer customer, @Nullable Error error, @Nullable ValidationError detail) {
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
    private final Clock clock;
    private final SecurityNotifier notifier;

    public SelfEditProfileUseCase(@NonNull CustomerRepository customers, @NonNull Clock clock,
                                  @NonNull SecurityNotifier notifier) {
        this.customers = customers;
        this.clock = clock;
        this.notifier = notifier;
    }

    @NonNull
    public Result execute(@NonNull User user, @Nullable String newEmail, @Nullable String newAddress,
                          boolean otpVerified) {
        if (user.getRole() != Role.CUSTOMER) {
            return new Result(null, Error.FORBIDDEN, null);
        }
        if (!otpVerified) {
            return new Result(null, Error.OTP_REQUIRED, null);
        }
        String email = CustomerValidator.normalizeDigits(newEmail);
        if (email.isEmpty()) {
            return new Result(null, Error.INVALID_EMAIL, ValidationError.EMPTY);
        }
        ValidationError emailError = CustomerValidator.validateEmail(email);
        if (emailError != null) {
            return new Result(null, Error.INVALID_EMAIL, emailError);
        }
        String address = CustomerValidator.normalizeName(newAddress);
        if (address.isEmpty()) {
            return new Result(null, Error.INVALID_ADDRESS, ValidationError.EMPTY);
        }
        ValidationError addressError = CustomerValidator.validateAddress(address);
        if (addressError != null) {
            return new Result(null, Error.INVALID_ADDRESS, addressError);
        }
        Customer current = customers.findByUid(user.getId());
        if (current == null) {
            return new Result(null, Error.NOT_FOUND, null);
        }
        if (email.equals(current.getEmail()) && address.equals(current.getAddress())) {
            return new Result(null, Error.NO_CHANGE, null);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("email", current.getEmail());
        before.put("address", current.getAddress());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("email", email);
        after.put("address", address);
        AuditLog log = new AuditLog(auditId(user.getId(), before, after), user.getId(),
                AuditAction.CUSTOMER_SELF_EDIT, user.getId(), before, after, clock.instant());
        try {
            if (!customers.updateOwnContact(user.getId(), email, address, log)) {
                return new Result(null, Error.NOT_FOUND, null);
            }
        } catch (RuntimeException e) {
            return new Result(null, Error.SERVICE_UNAVAILABLE, null);
        }
        notifier.alert(user.getId(), "Thông tin cá nhân đã thay đổi",
                "Email và địa chỉ của bạn vừa được cập nhật. Nếu không phải bạn thực hiện, hãy liên hệ ngân hàng ngay.");
        return new Result(current.withContact(current.getPhone(), email, address), null, null);
    }

    /**
     * Id audit cố định theo uid và cặp (trước, sau): Security Rules tính lại đúng chuỗi này để buộc mỗi lần sửa hồ sơ phải
     * đi cùng đúng một audit (hex chữ HOA vì Rules toHexString() trả chữ hoa). Hệ quả: cùng một cặp (trước, sau) không ghi được lần hai (xem Security and Data Model).
     */
    @NonNull
    public static String auditId(@NonNull String uid, @NonNull Map<String, String> before,
                                 @NonNull Map<String, String> after) {
        String key = before.get("email") + "|" + before.get("address") + "|" + after.get("email") + "|"
                + after.get("address");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder("selfedit-").append(uid).append('-');
            for (byte b : digest) {
                hex.append(String.format(Locale.ROOT, "%02X", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
