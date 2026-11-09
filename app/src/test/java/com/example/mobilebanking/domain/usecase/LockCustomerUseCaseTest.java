package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.usecase.customer.LockCustomerUseCase;
import com.example.mobilebanking.domain.usecase.customer.UnlockCustomerUseCase;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class LockCustomerUseCaseTest {

    private static final String UID = "cus-0901234567";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeAudit audit;
    private List<String> alerts;
    private LockCustomerUseCase useCase;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        customers.list.add(Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.ACTIVE, KycStatus.ENROLLED));
        audit = new Fakes.FakeAudit();
        alerts = new ArrayList<>();
        useCase = new LockCustomerUseCase(customers, audit, Fakes.CLOCK, (userId, title, body) -> alerts.add(userId));
    }

    @Test
    public void officerLocksActiveCustomer_auditAndAlertWritten() {
        LockCustomerUseCase.Result result = useCase.execute(Fakes.OFFICER, UID, "  Khách báo  mất điện thoại ");
        assertTrue(result.isSuccess());
        assertEquals(CustomerStatus.LOCKED, customers.findByUid(UID).getStatus());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.LOCK_CUSTOMER, log.getAction());
        assertEquals(UID, log.getTargetId());
        assertEquals("ACTIVE", log.getBefore().get("status"));
        assertEquals("LOCKED", log.getAfter().get("status"));
        assertEquals("Khách báo mất điện thoại", log.getAfter().get("reason"));
        assertEquals(java.util.Collections.singletonList(UID), alerts);
    }

    @Test
    public void lockedCustomerCannotLogIn_andLockThenUnlockRoundTrips() {
        useCase.execute(Fakes.OFFICER, UID, "lý do");
        assertFalse(customers.findByUid(UID).isEligibleForAccounts());
        customers.unlock(UID);
        assertTrue(customers.findByUid(UID).isEligibleForAccounts());
    }

    @Test
    public void customerCannotLock() {
        assertEquals(LockCustomerUseCase.Error.FORBIDDEN, useCase.execute(Fakes.CUSTOMER_USER, UID, "lý do").getError());
        assertEquals(CustomerStatus.ACTIVE, customers.findByUid(UID).getStatus());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void reasonIsRequiredAndBounded() {
        assertEquals(LockCustomerUseCase.Error.REASON_REQUIRED, useCase.execute(Fakes.OFFICER, UID, " ").getError());
        String tooLong = new String(new char[UnlockCustomerUseCase.MAX_REASON_LENGTH + 1]).replace('\0', 'a');
        assertEquals(LockCustomerUseCase.Error.REASON_TOO_LONG, useCase.execute(Fakes.OFFICER, UID, tooLong).getError());
        assertEquals(CustomerStatus.ACTIVE, customers.findByUid(UID).getStatus());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void alreadyLockedPendingAndUnknownAreRejected() {
        customers.list.set(0, Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.LOCKED, KycStatus.ENROLLED));
        assertEquals(LockCustomerUseCase.Error.ALREADY_LOCKED, useCase.execute(Fakes.OFFICER, UID, "lý do").getError());
        customers.list.set(0, Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.PENDING_KYC, KycStatus.ENROLLED));
        assertEquals(LockCustomerUseCase.Error.NOT_ACTIVE, useCase.execute(Fakes.OFFICER, UID, "lý do").getError());
        assertEquals(LockCustomerUseCase.Error.NOT_FOUND, useCase.execute(Fakes.OFFICER, "ai-do", "lý do").getError());
        assertTrue(audit.logs.isEmpty());
    }
}
