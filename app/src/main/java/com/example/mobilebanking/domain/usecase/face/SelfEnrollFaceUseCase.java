package com.example.mobilebanking.domain.usecase.face;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.KycRepository;
import com.example.mobilebanking.domain.service.audit.AuditTrail;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Khách tự đăng ký và tự quét lại khuôn mặt trên điện thoại của mình (Figma V3), không cần cán bộ duyệt. Màn Cài đặt chỉ
 * mở màn quét lại sau khi khách nhập đúng PIN Smart OTP (kiểm ở giao diện, vì Security Rules không biết PIN). Cần đã có
 * hồ sơ kyc do cán bộ tạo lúc mở khách. Giữ nguyên ảnh CCCD do cán bộ chụp. Audit SELF_ENROLL_FACE chỉ có modelVersion và
 * enrolledAt, không có vector hay ảnh.
 */
public final class SelfEnrollFaceUseCase {

    /** Trạng thái đăng ký khuôn mặt của khách, quyết định màn hiển thị. */
    public enum Status {
        /** Chưa có hồ sơ kyc của khách (khách cũ): hướng dẫn đến quầy để cán bộ tạo hồ sơ. */
        NOT_ALLOWED,
        /** Khách được quét lần đầu: có hồ sơ kyc nhưng chưa có khuôn mặt. */
        OPEN,
        /** Đã có khuôn mặt (quét lại bằng hàng "Quét lại khuôn mặt" trong Cài đặt, sau khi nhập PIN). */
        ENROLLED,
        /** Không đọc được hồ sơ (mất mạng). */
        UNAVAILABLE
    }

    private final KycRepository kyc;
    private final AuditTrail audit;
    private final Clock clock;

    public SelfEnrollFaceUseCase(@NonNull KycRepository kyc, @NonNull AuditLogRepository auditLog,
                                 @NonNull Clock clock) {
        this.kyc = kyc;
        this.audit = new AuditTrail(auditLog, clock);
        this.clock = clock;
    }

    @NonNull
    public Status status(@NonNull String uid) {
        try {
            return statusOf(kyc.find(uid));
        } catch (RuntimeException e) {
            return Status.UNAVAILABLE;
        }
    }

    /**
     * Lưu khuôn mặt vừa quét. false khi chưa có hồ sơ kyc hoặc ghi lỗi (khách quét lại được).
     */
    public boolean enroll(@NonNull String uid, @NonNull FaceCapture face) {
        Instant now = clock.instant();
        try {
            KycRecord current = kyc.find(uid);
            if (current == null) {
                return false;
            }
            kyc.save(current.withSelfEnrolledFace(face.getEmbedding(), face.getFaceJpegBase64(),
                    face.getModelVersion(), now));
        } catch (RuntimeException e) {
            return false;
        }
        Map<String, String> after = new LinkedHashMap<>();
        after.put("modelVersion", face.getModelVersion());
        after.put("enrolledAt", now.toString());
        try {
            audit.record(uid, AuditAction.SELF_ENROLL_FACE, uid, Collections.<String, String>emptyMap(), after);
        } catch (RuntimeException e) {
            // Khuôn mặt đã lưu; thiếu một dòng audit không làm khách phải quét lại
        }
        return true;
    }

    @NonNull
    static Status statusOf(KycRecord record) {
        if (record == null) {
            return Status.NOT_ALLOWED;
        }
        return record.hasEmbedding() ? Status.ENROLLED : Status.OPEN;
    }
}
