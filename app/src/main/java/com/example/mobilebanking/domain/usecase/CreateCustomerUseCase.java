package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.CustomerDraft;
import com.example.mobilebanking.domain.model.CustomerStatus;
import com.example.mobilebanking.domain.model.KycStatus;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.rules.TempPasswordGenerator;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Cán bộ tạo khách hàng sau khi đã nhập thông tin và hoàn tất eKYC ở quầy: cấp CIF, sinh mật khẩu tạm, lưu hồ sơ
 * ở trạng thái ACTIVE/ENROLLED và ghi audit log CREATE_CUSTOMER rồi ENROLL_KYC. Mật khẩu tạm và CCCD không vào log.
 */
public class CreateCustomerUseCase {

    /** Khách vừa tạo kèm mật khẩu tạm (chỉ hiện một lần ở màn Thành công). */
    public static final class Created {
        private final Customer customer;
        private final String tempPassword;

        Created(@NonNull Customer customer, @NonNull String tempPassword) {
            this.customer = customer;
            this.tempPassword = tempPassword;
        }

        @NonNull
        public Customer getCustomer() {
            return customer;
        }

        @NonNull
        public String getTempPassword() {
            return tempPassword;
        }
    }

    private final CustomerRepository customers;
    private final AuditTrail audit;
    private final Clock clock;
    private final Random random;

    public CreateCustomerUseCase(@NonNull CustomerRepository customers, @NonNull AuditLogRepository auditLogs,
                                 @NonNull Clock clock, @NonNull Random random) {
        this.customers = customers;
        this.audit = new AuditTrail(auditLogs, clock);
        this.clock = clock;
        this.random = random;
    }

    @NonNull
    public OfficerResult<Created> execute(@NonNull User actor, @NonNull CustomerDraft draft) {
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

        Map<String, String> before = new LinkedHashMap<>();
        before.put("status", CustomerStatus.PENDING_KYC.name());
        before.put("kycStatus", KycStatus.NONE.name());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("status", CustomerStatus.ACTIVE.name());
        after.put("kycStatus", KycStatus.ENROLLED.name());
        audit.record(actor.getId(), AuditAction.ENROLL_KYC, uid, before, after);

        return OfficerResult.ok(new Created(customer, tempPassword));
    }
}
