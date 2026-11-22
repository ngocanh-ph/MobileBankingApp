package com.example.mobilebanking.domain.usecase.face;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.domain.model.system.OfficerResult;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.KycRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.service.audit.AuditTrail;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cán bộ nhắc khách tự quét khuôn mặt (lần đầu khách quét được ngay, không cần quyền) và mở hoặc đóng quyền QUÉT LẠI cho
 * khách đã đăng ký (Figma V3). Khách chưa có hồ sơ kyc thì tạo bản ghi giữ chỗ (không vector) kèm cờ mở quyền.
 * Mỗi lần thay đổi ghi audit FACE_ENROLLMENT_PERMISSION, log chỉ có cờ {@code open}.
 */
public final class FaceEnrollmentPermissionUseCase {

    private final CustomerRepository customers;
    private final KycRepository kyc;
    private final NotificationRepository notifications;
    private final AuditTrail audit;
    private final Clock clock;

    public FaceEnrollmentPermissionUseCase(@NonNull CustomerRepository customers, @NonNull KycRepository kyc,
                                           @NonNull NotificationRepository notifications,
                                           @NonNull AuditLogRepository auditLog, @NonNull Clock clock) {
        this.customers = customers;
        this.kyc = kyc;
        this.notifications = notifications;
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

    /** Báo khách đã được mở quyền: bấm thông báo mở thẳng màn đăng ký khuôn mặt. Không báo được thì bỏ qua (quyền đã mở). */
    private void notifyCustomer(@NonNull String customerUid) {
        try {
            Instant now = clock.instant();
            notifications.add(customerUid, new Notification("ntf-face-" + now.toEpochMilli(),
                    Notification.Type.KYC_ENROLLED, "Đăng ký khuôn mặt",
                    "Cán bộ nhắc bạn đăng ký khuôn mặt để xác thực giao dịch giá trị cao. Bấm để quét khuôn mặt ngay.", now, false,
                    "face/enroll"));
        } catch (RuntimeException e) {
            // Thông báo chỉ là tiện ích; khách vẫn thấy quyền ở màn Khuôn mặt
        }
    }

    /**
     * "Khách tự đăng ký trên app" (Figma: Gửi yêu cầu): bảo đảm quyền đang mở rồi luôn gửi thông báo cho khách, kể cả khi
     * quyền đã mở sẵn từ lúc tạo khách (khi đó {@link #setOpen} không gửi lại). Khách đã có khuôn mặt thì không gửi.
     */
    @NonNull
    public OfficerResult<Boolean> sendRequest(@NonNull User officer, @NonNull String customerUid) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return OfficerResult.fail(OfficerError.FORBIDDEN);
        }
        if (isEnrolled(customerUid)) {
            return OfficerResult.fail(OfficerError.FACE_ALREADY_ENROLLED);
        }
        boolean wasOpen = isOpen(customerUid);
        OfficerResult<Boolean> result = setOpen(officer, customerUid, true);
        if (result.isSuccess() && wasOpen) {
            notifyCustomer(customerUid);
        }
        return result;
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
            if (open) {
                notifyCustomer(customerUid);
            }
        }
        return OfficerResult.ok(open);
    }
}
