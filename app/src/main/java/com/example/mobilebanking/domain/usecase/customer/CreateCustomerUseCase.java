package com.example.mobilebanking.domain.usecase.customer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerDraft;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.IdPhotos;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.domain.model.system.OfficerResult;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.KycRepository;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.rules.TempPasswordGenerator;
import com.example.mobilebanking.domain.service.audit.AuditTrail;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Cán bộ tạo khách hàng sau khi đã nhập thông tin và chụp CCCD ở quầy: cấp CIF, sinh mật khẩu tạm, lưu hồ sơ ở trạng thái
 * ACTIVE/ENROLLED rồi ghi audit log CREATE_CUSTOMER và ENROLL_KYC. Nếu cán bộ đã quét khuôn mặt thì ghi thêm
 * kyc/{uid} đầy đủ (vector, ảnh nén, modelVersion, enrolledBy, enrolledAt); chọn "đăng ký sau" thì khách vẫn được tạo nhưng
 * CHƯA có khuôn mặt (kyc giữ chỗ, không vector). Mật khẩu tạm, CCCD, vector và ảnh không vào log.
 */
public class CreateCustomerUseCase {

    /** Khách vừa tạo kèm mật khẩu tạm (chỉ hiện một lần ở màn Thành công). */
    public static final class Created {
        private final Customer customer;
        private final String tempPassword;
        private final boolean faceEnrolled;

        Created(@NonNull Customer customer, @NonNull String tempPassword, boolean faceEnrolled) {
            this.customer = customer;
            this.tempPassword = tempPassword;
            this.faceEnrolled = faceEnrolled;
        }

        @NonNull
        public Customer getCustomer() {
            return customer;
        }

        @NonNull
        public String getTempPassword() {
            return tempPassword;
        }

        /** true khi kyc/{uid} đã có vector khuôn mặt thật. */
        public boolean isFaceEnrolled() {
            return faceEnrolled;
        }
    }

    private final CustomerRepository customers;
    private final KycRepository kyc;
    private final AuditTrail audit;
    private final Clock clock;
    private final Random random;

    public CreateCustomerUseCase(@NonNull CustomerRepository customers, @NonNull KycRepository kyc,
                                 @NonNull AuditLogRepository auditLogs, @NonNull Clock clock, @NonNull Random random) {
        this.customers = customers;
        this.kyc = kyc;
        this.audit = new AuditTrail(auditLogs, clock);
        this.clock = clock;
        this.random = random;
    }

    /** Tạo khách chưa có khuôn mặt ("đăng ký sau"). */
    @NonNull
    public OfficerResult<Created> execute(@NonNull User actor, @NonNull CustomerDraft draft) {
        return execute(actor, draft, null);
    }

    /** @param face kết quả quét mặt tại quầy, hoặc null khi cán bộ chọn đăng ký sau. */
    @NonNull
    public OfficerResult<Created> execute(@NonNull User actor, @NonNull CustomerDraft draft,
                                          @Nullable FaceCapture face) {
        return execute(actor, draft, face, null);
    }

    /**
     * @param face    kết quả quét mặt tại quầy, hoặc null khi cán bộ chọn đăng ký sau
     * @param idPhotos ảnh hai mặt CCCD đã chụp (JPEG Base64), lưu cùng kyc/{uid}; null nếu không có
     */
    @NonNull
    public OfficerResult<Created> execute(@NonNull User actor, @NonNull CustomerDraft draft,
                                          @Nullable FaceCapture face, @Nullable IdPhotos idPhotos) {
        if (!RoleGuard.canAccessOfficer(actor)) {
            return OfficerResult.fail(OfficerError.FORBIDDEN);
        }
        if (customers.findByPhone(draft.getPhone()) != null) {
            return OfficerResult.fail(OfficerError.DUPLICATE_PHONE);
        }
        if (customers.findByNationalId(draft.getNationalId()) != null) {
            return OfficerResult.fail(OfficerError.DUPLICATE_NATIONAL_ID);
        }

        String uid = "cus-" + draft.getPhone();
        String cif = customers.nextCif();
        Customer draftCustomer = new Customer(uid, cif, draft.getFullName(), draft.getNationalId(), draft.getPhone(),
                draft.getDateOfBirth(), draft.getAddress(), draft.getEmail(), CustomerStatus.ACTIVE,
                KycStatus.ENROLLED, clock.instant(), actor.getId());
        String tempPassword = TempPasswordGenerator.generate(random);
        Customer customer = customers.register(draftCustomer, tempPassword);
        uid = customer.getUid();

        Map<String, String> created = new LinkedHashMap<>();
        created.put("cif", cif);
        created.put("fullName", customer.getFullName());
        created.put("phone", customer.getPhone());
        created.put("status", CustomerStatus.PENDING_KYC.name());
        created.put("kycStatus", KycStatus.NONE.name());
        audit.recordCreate(actor.getId(), AuditAction.CREATE_CUSTOMER, uid, created);

        // Khách đã được tạo cùng kyc giữ chỗ; có khuôn mặt thì ghi đè bằng hồ sơ đầy đủ. Ghi lỗi không làm mất khách vừa tạo:
        // khách coi như chưa đăng ký mặt và cán bộ đăng ký sau.
        Instant enrolledAt = clock.instant();
        boolean faceEnrolled = false;
        boolean idStored = false;
        String idFront = idPhotos == null ? null : idPhotos.getFrontBase64();
        String idBack = idPhotos == null ? null : idPhotos.getBackBase64();
        if (face != null) {
            try {
                kyc.save(new KycRecord(uid, face.getEmbedding(), face.getFaceJpegBase64(), face.getModelVersion(),
                        actor.getId(), enrolledAt, idFront, idBack));
                faceEnrolled = true;
                idStored = idPhotos != null;
            } catch (RuntimeException e) {
                faceEnrolled = false;
            }
        }
        if (!faceEnrolled) {
            // Khách tự quét khuôn mặt sau (Figma V3): bản ghi giữ chỗ không vector, mang ảnh CCCD (nếu có). Lần đầu khách
            // quét được ngay nên cờ quyền quét lại để đóng.
            try {
                kyc.save(new KycRecord(uid, null, null, "mock", actor.getId(), enrolledAt, idFront, idBack, false));
                idStored = idPhotos != null;
            } catch (RuntimeException e) {
                idStored = false;
            }
        }

        Map<String, String> before = new LinkedHashMap<>();
        before.put("status", CustomerStatus.PENDING_KYC.name());
        before.put("kycStatus", KycStatus.NONE.name());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("status", CustomerStatus.ACTIVE.name());
        after.put("kycStatus", KycStatus.ENROLLED.name());
        after.put("face", faceEnrolled ? "ENROLLED" : "NOT_ENROLLED");
        after.put("idPhotos", idStored ? "STORED" : "NOT_STORED");
        if (faceEnrolled) {
            after.put("modelVersion", face.getModelVersion());
            after.put("enrolledAt", enrolledAt.toString());
        }
        audit.record(actor.getId(), AuditAction.ENROLL_KYC, uid, before, after);

        return OfficerResult.ok(new Created(customer, tempPassword, faceEnrolled));
    }
}
