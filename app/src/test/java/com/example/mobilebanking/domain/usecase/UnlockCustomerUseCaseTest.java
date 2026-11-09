package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.usecase.customer.UnlockCustomerUseCase;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class UnlockCustomerUseCaseTest {

    private static final String UID = "cus-0901234567";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeAudit audit;
    private List<String> alerts;
    private UnlockCustomerUseCase useCase;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        customers.list.add(Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.LOCKED, KycStatus.ENROLLED));
        audit = new Fakes.FakeAudit();
        alerts = new ArrayList<>();
        useCase = new UnlockCustomerUseCase(customers, audit, Fakes.CLOCK, (userId, title, body) -> alerts.add(userId));
    }

    @Test
    public void officerUnlocksLockedCustomer_auditAndAlertWritten() {
        UnlockCustomerUseCase.Result result = useCase.execute(Fakes.OFFICER, UID, "  Đã đối chiếu  CCCD tại quầy ");
        assertTrue(result.isSuccess());
        assertEquals(CustomerStatus.ACTIVE, customers.findByUid(UID).getStatus());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.UNLOCK_CUSTOMER, log.getAction());
        assertEquals(UID, log.getTargetId());
        assertEquals("LOCKED", log.getBefore().get("status"));
        assertEquals("ACTIVE", log.getAfter().get("status"));
        assertEquals("Đã đối chiếu CCCD tại quầy", log.getAfter().get("reason"));
        assertEquals(java.util.Collections.singletonList(UID), alerts);
    }

    @Test
    public void customerCannotUnlock() {
        assertEquals(UnlockCustomerUseCase.Error.FORBIDDEN,
                useCase.execute(Fakes.CUSTOMER_USER, UID, "lý do").getError());
        assertEquals(CustomerStatus.LOCKED, customers.findByUid(UID).getStatus());
        assertTrue(audit.logs.isEmpty());
        assertTrue(alerts.isEmpty());
    }

    @Test
    public void reasonIsRequiredAndBounded() {
        assertEquals(UnlockCustomerUseCase.Error.REASON_REQUIRED, useCase.execute(Fakes.OFFICER, UID, "  ").getError());
        String tooLong = new String(new char[UnlockCustomerUseCase.MAX_REASON_LENGTH + 1]).replace('\0', 'a');
        assertEquals(UnlockCustomerUseCase.Error.REASON_TOO_LONG, useCase.execute(Fakes.OFFICER, UID, tooLong).getError());
        assertEquals(CustomerStatus.LOCKED, customers.findByUid(UID).getStatus());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void onlyLockedCustomersCanBeUnlocked_andUnknownUidIsNotFound() {
        customers.list.set(0, Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.ACTIVE, KycStatus.ENROLLED));
        assertEquals(UnlockCustomerUseCase.Error.NOT_LOCKED, useCase.execute(Fakes.OFFICER, UID, "lý do").getError());
        assertEquals(UnlockCustomerUseCase.Error.NOT_FOUND, useCase.execute(Fakes.OFFICER, "ai-do", "lý do").getError());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void lockedCustomerIsNotEligibleForAccountsUntilUnlocked() {
        assertEquals(false, customers.findByUid(UID).isEligibleForAccounts());
        useCase.execute(Fakes.OFFICER, UID, "lý do");
        assertEquals(true, customers.findByUid(UID).isEligibleForAccounts());
    }
}
