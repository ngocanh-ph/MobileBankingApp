package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.KycRecord;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.KycRepository;
import com.example.mobilebanking.domain.rules.RoleGuard;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cán bộ mở hoặc đóng quyền để khách tự quét khuôn mặt trên điện thoại của mình (Figma V3, mô hình khách tự đăng ký).
 * Cán bộ không còn quét mặt hộ khách. Khách chưa có hồ sơ kyc thì tạo bản ghi giữ chỗ (không vector) kèm cờ mở quyền.
 * Mỗi lần thay đổi ghi audit FACE_ENROLLMENT_PERMISSION, log chỉ có cờ {@code open}.
 */
public final class FaceEnrollmentPermissionUseCase {

    private final CustomerRepository customers;
    private final KycRepository kyc;
    private final AuditTrail audit;
    private final Clock clock;

    public FaceEnrollmentPermissionUseCase(@NonNull CustomerRepository customers, @NonNull KycRepository kyc,
                                           @NonNull AuditLogRepository auditLog, @NonNull Clock clock) {
        this.customers = customers;
        this.kyc = kyc;
        this.audit = new AuditTrail(auditLog, clock);
        this.clock = clock;
    }

    /** Khách này đang được mở quyền đăng ký khuôn mặt chưa. Lỗi đọc coi như đóng. */
    public boolean isOpen(@NonNull String customerUid) {
        try {
            KycRecord record = kyc.find(customerUid);
            return record != null && record.isEnrollmentOpen();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Khách đã có vector khuôn mặt dùng được chưa. Lỗi đọc coi như chưa có. */
    public boolean isEnrolled(@NonNull String customerUid) {
        try {
            KycRecord record = kyc.find(customerUid);
            return record != null && record.hasEmbedding();
        } catch (RuntimeException e) {
            return false;
        }
    }

    @NonNull
    public OfficerResult<Boolean> setOpen(@NonNull User officer, @NonNull String customerUid, boolean open) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return OfficerResult.fail(OfficerError.FORBIDDEN);
        }
        Customer customer = customers.findByUid(customerUid);
        if (customer == null) {
            return OfficerResult.fail(OfficerError.CUSTOMER_NOT_FOUND);
        }
        boolean wasOpen;
        try {
            KycRecord record = kyc.find(customerUid);
            if (record == null) {
                // Khách chưa có hồ sơ kyc: tạo bản giữ chỗ (không vector) mang cờ quyền
                kyc.save(new KycRecord(customerUid, null, null, "mock", officer.getId(), clock.instant(), null, null,
                        open));
                wasOpen = false;
            } else {
                wasOpen = record.isEnrollmentOpen();
                if (wasOpen != open) {
                    kyc.setEnrollmentOpen(customerUid, open);
                }
            }
        } catch (RuntimeException e) {
            return OfficerResult.fail(OfficerError.SERVICE_UNAVAILABLE);
        }
        if (wasOpen != open) {
            Map<String, String> before = new LinkedHashMap<>();
            before.put("open", Boolean.toString(wasOpen));
            Map<String, String> after = new LinkedHashMap<>();
            after.put("open", Boolean.toString(open));
            audit.record(officer.getId(), AuditAction.FACE_ENROLLMENT_PERMISSION, customerUid, before, after);
        }
        return OfficerResult.ok(open);
    }
}
