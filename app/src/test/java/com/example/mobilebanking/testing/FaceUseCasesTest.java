package com.example.mobilebanking.testing;

import com.example.mobilebanking.domain.usecase.identity.FaceVerifyUseCase;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.rules.identity.FaceMatcher;
import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.model.officer.CustomerStatus;
import com.example.mobilebanking.domain.model.identity.KycRecord;
import com.example.mobilebanking.domain.model.identity.KycStatus;

import org.junit.Before;
import org.junit.Test;

public class FaceUseCasesTest {

    private static final String UID = "cus-0901234567";
    private static final String MODEL = "tflite-112-128-nchw-x2";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeAudit audit;
    private Fakes.FakeKyc kyc;
    private FaceVerifyUseCase verify;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        customers.list.add(Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.ACTIVE, KycStatus.ENROLLED));
        audit = new Fakes.FakeAudit();
        kyc = new Fakes.FakeKyc();
        verify = new FaceVerifyUseCase(kyc, audit, Fakes.CLOCK);
    }

    // ---- FaceVerifyUseCase ----

    @Test
    public void notEnrolled_whenNoRecordOrPlaceholder() {
        assertFalse(verify.isEnrolled(UID));
        kyc.records.put(UID, new KycRecord(UID, null, null, "mock", "off", Fakes.CLOCK.instant()));
        assertFalse(verify.isEnrolled(UID));
        assertEquals(FaceMatcher.Outcome.NOT_ENROLLED, verify.check(UID, new float[]{1f, 0f}, MODEL, 0.5));
    }

    @Test
    public void enrolledCustomer_matchesOwnFace_andRejectsOtherFace() {
        kyc.records.put(UID, new KycRecord(UID, new float[]{1f, 0f}, null, MODEL, "off", Fakes.CLOCK.instant()));
        assertTrue(verify.isEnrolled(UID));
        assertEquals(FaceMatcher.Outcome.MATCH, verify.check(UID, new float[]{1f, 0f}, MODEL, 0.5));
        assertEquals(FaceMatcher.Outcome.MISMATCH, verify.check(UID, new float[]{0f, 1f}, MODEL, 0.5));
    }

    @Test
    public void readFailure_isNeverAMatch() {
        kyc.records.put(UID, new KycRecord(UID, new float[]{1f, 0f}, null, MODEL, "off", Fakes.CLOCK.instant()));
        kyc.failOnFind = true;
        assertEquals(FaceMatcher.Outcome.MISMATCH, verify.check(UID, new float[]{1f, 0f}, MODEL, 0.5));
        assertFalse(verify.isEnrolled(UID));
    }

    @Test
    public void exhausted_writesAuditWithoutFaceData() {
        verify.recordExhausted(UID, "txn-1", 3);
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.FACE_VERIFY_FAILED, log.getAction());
        assertEquals(UID, log.getActorUid());
        assertEquals("txn-1", log.getAfter().get("txnId"));
        assertEquals("3", log.getAfter().get("attempts"));
        assertEquals(2, log.getAfter().size());
    }

}
