package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.rules.ValidationError;
import com.example.mobilebanking.domain.usecase.customer.SelfEditProfileUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Khối 13B: khách tự sửa email và địa chỉ (Smart OTP, validate, audit before/after, thông báo, không đụng trường khác). */
public class SelfEditProfileUseCaseTest {

    private Fakes.FakeCustomers customers;
    private final List<String> alerts = new ArrayList<>();
    private SelfEditProfileUseCase useCase;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        customers.list.add(new Customer(Fakes.CUSTOMER_USER.getId(), "0012345", "Phạm Ngọc Anh", "079201001234",
                "0901234567", LocalDate.of(2005, 11, 25), "12 Nguyễn Văn Linh", "cu@mail.com",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, Instant.parse("2026-10-01T00:00:00Z"), "off-officer01"));
        useCase = new SelfEditProfileUseCase(customers, Fakes.CLOCK, (uid, title, body) -> alerts.add(uid + "|" + title));
    }

    @Test
    public void success_changesOnlyEmailAndAddress_writesAuditAndNotifies() {
        SelfEditProfileUseCase.Result result = useCase.execute(Fakes.CUSTOMER_USER, "  moi@mail.com ",
                "  2  Đường Mới,   Q.7 ", true);

        assertTrue(result.isSuccess());
        Customer saved = customers.findByUid(Fakes.CUSTOMER_USER.getId());
        assertEquals("moi@mail.com", saved.getEmail());
        assertEquals("2 Đường Mới, Q.7", saved.getAddress());
        assertEquals("0901234567", saved.getPhone());
        assertEquals("Phạm Ngọc Anh", saved.getFullName());
        assertEquals("079201001234", saved.getNationalId());
        assertEquals(LocalDate.of(2005, 11, 25), saved.getDateOfBirth());

        assertEquals(1, customers.ownEditAudits.size());
        AuditLog log = customers.ownEditAudits.get(0);
        assertEquals(AuditAction.CUSTOMER_SELF_EDIT, log.getAction());
        assertEquals(Fakes.CUSTOMER_USER.getId(), log.getActorUid());
        assertEquals(Fakes.CUSTOMER_USER.getId(), log.getTargetId());
        assertEquals("cu@mail.com", log.getBefore().get("email"));
        assertEquals("12 Nguyễn Văn Linh", log.getBefore().get("address"));
        assertEquals("moi@mail.com", log.getAfter().get("email"));
        assertEquals("2 Đường Mới, Q.7", log.getAfter().get("address"));
        assertEquals(2, log.getBefore().size());
        assertEquals(2, log.getAfter().size());
        assertEquals(1, alerts.size());
        assertTrue(alerts.get(0).startsWith(Fakes.CUSTOMER_USER.getId() + "|"));
    }

    @Test
    public void withoutOtp_rejectedAndNothingChanges() {
        SelfEditProfileUseCase.Result result = useCase.execute(Fakes.CUSTOMER_USER, "moi@mail.com", "Địa chỉ mới", false);

        assertFalse(result.isSuccess());
        assertEquals(SelfEditProfileUseCase.Error.OTP_REQUIRED, result.getError());
        assertEquals("cu@mail.com", customers.findByUid(Fakes.CUSTOMER_USER.getId()).getEmail());
        assertTrue(customers.ownEditAudits.isEmpty());
        assertTrue(alerts.isEmpty());
    }

    @Test
    public void invalidEmailOrEmptyAddress_rejected() {
        assertEquals(ValidationError.EMPTY,
                useCase.execute(Fakes.CUSTOMER_USER, "", "Địa chỉ", true).getDetail());
        assertEquals(SelfEditProfileUseCase.Error.INVALID_EMAIL,
                useCase.execute(Fakes.CUSTOMER_USER, "   ", "Địa chỉ", true).getError());
        assertEquals(ValidationError.INVALID_FORMAT,
                useCase.execute(Fakes.CUSTOMER_USER, "khong-phai-email", "Địa chỉ", true).getDetail());
        SelfEditProfileUseCase.Result emptyAddress = useCase.execute(Fakes.CUSTOMER_USER, "a@b.co", "   ", true);
        assertEquals(SelfEditProfileUseCase.Error.INVALID_ADDRESS, emptyAddress.getError());
        assertEquals(ValidationError.EMPTY, emptyAddress.getDetail());
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < 201; i++) {
            tooLong.append('x');
        }
        assertEquals(SelfEditProfileUseCase.Error.INVALID_ADDRESS,
                useCase.execute(Fakes.CUSTOMER_USER, "a@b.co", tooLong.toString(), true).getError());
        assertTrue(customers.ownEditAudits.isEmpty());
    }

    @Test
    public void noChange_rejected() {
        SelfEditProfileUseCase.Result result = useCase.execute(Fakes.CUSTOMER_USER, "cu@mail.com",
                "12 Nguyễn  Văn Linh", true);

        assertEquals(SelfEditProfileUseCase.Error.NO_CHANGE, result.getError());
        assertTrue(customers.ownEditAudits.isEmpty());
    }

    @Test
    public void officerCannotUseCustomerPath() {
        SelfEditProfileUseCase.Result result = useCase.execute(Fakes.OFFICER, "a@b.co", "Địa chỉ", true);

        assertEquals(SelfEditProfileUseCase.Error.FORBIDDEN, result.getError());
    }

    @Test
    public void offline_reportsUnavailableAndSendsNoNotification() {
        customers.failOnOwnEdit = true;

        SelfEditProfileUseCase.Result result = useCase.execute(Fakes.CUSTOMER_USER, "moi@mail.com", "Địa chỉ mới", true);

        assertEquals(SelfEditProfileUseCase.Error.SERVICE_UNAVAILABLE, result.getError());
        assertEquals("cu@mail.com", customers.findByUid(Fakes.CUSTOMER_USER.getId()).getEmail());
        assertTrue(alerts.isEmpty());
    }

    @Test
    public void auditId_isStablePerPairAndMatchesRulesFormat() {
        Map<String, String> before = new LinkedHashMap<>();
        before.put("email", "cu@mail.com");
        before.put("address", "1 Đường Cũ");
        Map<String, String> after = new LinkedHashMap<>();
        after.put("email", "moi@mail.com");
        after.put("address", "2 Đường Mới");

        String id = SelfEditProfileUseCase.auditId("u1", before, after);

        // "selfedit-" + uid + "-" + SHA-256 chữ HOA của "trước|trước|sau|sau" (cùng công thức với Security Rules)
        assertTrue(id.matches("selfedit-u1-[0-9A-F]{64}"));
        assertEquals(id, SelfEditProfileUseCase.auditId("u1", before, after));
        after.put("address", "3 Đường Khác");
        assertFalse(id.equals(SelfEditProfileUseCase.auditId("u1", before, after)));
    }
}
