package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.usecase.face.EnrollFaceAtCounterUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.Instant;

public class EnrollFaceAtCounterUseCaseTest {

    private static final String UID = "cus-0901234567";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeKyc kyc;
    private Fakes.FakeAudit audit;
    private EnrollFaceAtCounterUseCase useCase;
    private FaceCapture face;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        customers.list.add(Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.ACTIVE, KycStatus.ENROLLED));
        kyc = new Fakes.FakeKyc();
        audit = new Fakes.FakeAudit();
        useCase = new EnrollFaceAtCounterUseCase(customers, kyc, audit, Fakes.CLOCK);
        face = new FaceCapture(new float[16], "jpeg-data", "mobilefacenet-v1");
    }

    @Test
    public void officerEnrollsFaceAfterConsent_embeddingSavedWithoutPhotoAndAuditHasNoBiometrics() {
        assertNull(useCase.enroll(Fakes.OFFICER, UID, face, true));
        KycRecord saved = kyc.records.get(UID);
        assertTrue(saved.hasEmbedding());
        assertNull(saved.getFaceJpegBase64());
        assertFalse(saved.isEnrollmentOpen());
        assertEquals(Fakes.OFFICER.getId(), saved.getEnrolledBy());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.ENROLL_FACE_AT_COUNTER, log.getAction());
        assertEquals(UID, log.getTargetId());
        assertEquals("true", log.getAfter().get("consent"));
        assertEquals("mobilefacenet-v1", log.getAfter().get("modelVersion"));
        assertEquals(3, log.getAfter().size());
        assertTrue(log.getBefore().isEmpty());
    }

    @Test
    public void keepsIdPhotosAndClosesPermissionWhenPlaceholderExisted() {
        kyc.records.put(UID, new KycRecord(UID, null, null, "mock", "off", Instant.EPOCH, "front", "back", true));
        assertNull(useCase.enroll(Fakes.OFFICER, UID, face, true));
        KycRecord saved = kyc.records.get(UID);
        assertEquals("front", saved.getIdFrontBase64());
        assertEquals("back", saved.getIdBackBase64());
        assertFalse(saved.isEnrollmentOpen());
    }

    @Test
    public void consentIsRequired_nothingSaved() {
        assertEquals(EnrollFaceAtCounterUseCase.Error.CONSENT_REQUIRED, useCase.enroll(Fakes.OFFICER, UID, face, false));
        assertTrue(kyc.records.isEmpty());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void customerCannotUseCounterEnrollment() {
        assertEquals(EnrollFaceAtCounterUseCase.Error.FORBIDDEN, useCase.enroll(Fakes.CUSTOMER_USER, UID, face, true));
        assertTrue(kyc.records.isEmpty());
    }

    @Test
    public void existingFaceIsNeverOverwritten() {
        kyc.records.put(UID, new KycRecord(UID, new float[16], null, "v0", "cus", Instant.EPOCH));
        assertEquals(EnrollFaceAtCounterUseCase.Error.ALREADY_ENROLLED, useCase.enroll(Fakes.OFFICER, UID, face, true));
        assertEquals("v0", kyc.records.get(UID).getModelVersion());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void unknownCustomerAndOfflineAreReported() {
        assertEquals(EnrollFaceAtCounterUseCase.Error.CUSTOMER_NOT_FOUND,
                useCase.enroll(Fakes.OFFICER, "cus-unknown", face, true));
        kyc.failOnSave = true;
        assertEquals(EnrollFaceAtCounterUseCase.Error.SERVICE_UNAVAILABLE, useCase.enroll(Fakes.OFFICER, UID, face, true));
        assertTrue(audit.logs.isEmpty());
    }
}
