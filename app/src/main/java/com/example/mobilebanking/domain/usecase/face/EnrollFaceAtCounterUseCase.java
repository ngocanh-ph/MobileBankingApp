package com.example.mobilebanking.domain.usecase.face;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.KycRepository;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.service.audit.AuditTrail;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cán bộ hỗ trợ quét khuôn mặt cho khách ngay tại quầy (Figma: Xác thực sinh trắc học, "Hỗ trợ quét tại quầy"), dành cho
 * khách không tự quét được trên điện thoại. Chỉ làm sau khi khách đồng ý (cờ consent bắt buộc) và khách chưa có khuôn mặt,
 * để cán bộ không âm thầm ghi đè sinh trắc học đã có. Chỉ lưu vector, không lưu ảnh mặt. Audit ENROLL_FACE_AT_COUNTER
 * chỉ có modelVersion, enrolledAt và consent.
 */
public final class EnrollFaceAtCounterUseCase {

    public enum Error { FORBIDDEN, CONSENT_REQUIRED, CUSTOMER_NOT_FOUND, ALREADY_ENROLLED, SERVICE_UNAVAILABLE }

    private final CustomerRepository customers;
    private final KycRepository kyc;
    private final AuditTrail audit;
    private final Clock clock;

    public EnrollFaceAtCounterUseCase(@NonNull CustomerRepository customers, @NonNull KycRepository kyc,
                                      @NonNull AuditLogRepository auditLog, @NonNull Clock clock) {
        this.customers = customers;
        this.kyc = kyc;
        this.audit = new AuditTrail(auditLog, clock);
        this.clock = clock;
    }

    /** Lưu khuôn mặt vừa quét; trả null khi thành công, hoặc lý do bị từ chối. */
    @androidx.annotation.Nullable
    public Error enroll(@NonNull User officer, @NonNull String customerUid, @NonNull FaceCapture face,
                        boolean customerConsented) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return Error.FORBIDDEN;
        }
        if (!customerConsented) {
            return Error.CONSENT_REQUIRED;
        }
        Instant now = clock.instant();
        try {
            Customer customer = customers.findByUid(customerUid);
            if (customer == null) {
                return Error.CUSTOMER_NOT_FOUND;
            }
            KycRecord current = kyc.find(customerUid);
            if (current != null && current.hasEmbedding()) {
                return Error.ALREADY_ENROLLED;
            }
            KycRecord base = current != null ? current : new KycRecord(customerUid, null, null, face.getModelVersion(),
                    officer.getId(), now);
            kyc.save(base.withCounterEnrolledFace(face.getEmbedding(), face.getModelVersion(), officer.getId(), now));
        } catch (RuntimeException e) {
            return Error.SERVICE_UNAVAILABLE;
        }
        Map<String, String> after = new LinkedHashMap<>();
        after.put("modelVersion", face.getModelVersion());
        after.put("enrolledAt", now.toString());
        after.put("consent", "true");
        try {
            audit.record(officer.getId(), AuditAction.ENROLL_FACE_AT_COUNTER, customerUid,
                    Collections.<String, String>emptyMap(), after);
        } catch (RuntimeException e) {
            // Khuôn mặt đã lưu; thiếu một dòng audit không bắt cán bộ quét lại
        }
        return null;
    }
}
