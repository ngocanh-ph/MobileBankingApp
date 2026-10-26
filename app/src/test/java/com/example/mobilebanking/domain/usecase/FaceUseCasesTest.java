package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.face.FaceMatcher;
import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.AuditLog;
import com.example.mobilebanking.domain.model.CustomerStatus;
import com.example.mobilebanking.domain.model.KycRecord;
import com.example.mobilebanking.domain.model.KycStatus;
import com.example.mobilebanking.domain.repository.KycRepository;

import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class FaceUseCasesTest {

    private static final String UID = "cus-0901234567";
    private static final String MODEL = "tflite-112-128-nchw-x2";

    private static final class FakeKyc implements KycRepository {
        final Map<String, KycRecord> records = new HashMap<>();
        boolean failOnSave;
        boolean failOnFind;

        @Nullable
        @Override
        public KycRecord find(@NonNull String uid) {
            if (failOnFind) {
                throw new IllegalStateException("offline");
            }
            return records.get(uid);
        }

        @Override
        public void save(@NonNull KycRecord record) {
            if (failOnSave) {
                throw new IllegalStateException("offline");
            }
            records.put(record.getUid(), record);
        }
    }

    private Fakes.FakeCustomers customers;
    private Fakes.FakeAudit audit;
    private FakeKyc kyc;
    private FaceVerifyUseCase verify;
    private ReEnrollFaceUseCase reEnroll;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        customers.list.add(Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.ACTIVE, KycStatus.ENROLLED));
        audit = new Fakes.FakeAudit();
        kyc = new FakeKyc();
        verify = new FaceVerifyUseCase(kyc, audit, Fakes.CLOCK);
        reEnroll = new ReEnrollFaceUseCase(customers, kyc, audit, Fakes.CLOCK);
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

    // ---- ReEnrollFaceUseCase ----

    @Test
    public void officerReEnrolls_overwritesRecord_auditHasNoBiometrics() {
        kyc.records.put(UID, new KycRecord(UID, new float[]{0f, 1f}, "old", "old-model", "off-old",
                java.time.Instant.parse("2026-10-12T00:00:00Z")));
        float[] embedding = {1f, 0f};
        ReEnrollFaceUseCase.Result result = reEnroll.execute(Fakes.OFFICER, UID, "  Khách thay đổi   diện mạo ",
                embedding, "jpegBase64", MODEL);
        assertTrue(result.isSuccess());
        KycRecord saved = kyc.records.get(UID);
        assertArrayEquals(embedding, saved.getEmbedding(), 0f);
        assertEquals("jpegBase64", saved.getFaceJpegBase64());
        assertEquals(MODEL, saved.getModelVersion());
        assertEquals(Fakes.OFFICER.getId(), saved.getEnrolledBy());
        assertEquals(Fakes.CLOCK.instant(), saved.getEnrolledAt());

        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.RE_ENROLL_FACE, log.getAction());
        assertEquals(UID, log.getTargetId());
        assertEquals("old-model", log.getBefore().get("modelVersion"));
        assertEquals("2026-10-12T00:00:00Z", log.getBefore().get("enrolledAt"));
        assertEquals(MODEL, log.getAfter().get("modelVersion"));
        assertEquals("Khách thay đổi diện mạo", log.getAfter().get("reason"));
        // Không vector, không ảnh trong log
        assertFalse(log.getAfter().containsKey("embedding"));
        assertFalse(log.getAfter().containsKey("faceJpegBase64"));
        assertEquals(3, log.getAfter().size());
        assertEquals(2, log.getBefore().size());
    }

    @Test
    public void customerCannotReEnroll() {
        ReEnrollFaceUseCase.Result result = reEnroll.execute(Fakes.CUSTOMER_USER, UID, "lý do", new float[]{1f}, null,
                MODEL);
        assertEquals(ReEnrollFaceUseCase.Error.FORBIDDEN, result.getError());
        assertNull(kyc.records.get(UID));
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void reasonIsRequiredAndBounded() {
        assertEquals(ReEnrollFaceUseCase.Error.REASON_REQUIRED, reEnroll.validate(Fakes.OFFICER, UID, "   "));
        assertEquals(ReEnrollFaceUseCase.Error.REASON_REQUIRED, reEnroll.validate(Fakes.OFFICER, UID, null));
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < ReEnrollFaceUseCase.MAX_REASON_LENGTH + 1; i++) {
            tooLong.append('a');
        }
        assertEquals(ReEnrollFaceUseCase.Error.REASON_TOO_LONG, reEnroll.validate(Fakes.OFFICER, UID, tooLong.toString()));
        assertNull(reEnroll.validate(Fakes.OFFICER, UID, "Khách thay đổi diện mạo"));
    }

    @Test
    public void unknownCustomer_andEmptyEmbedding_andSaveFailure() {
        assertEquals(ReEnrollFaceUseCase.Error.NOT_FOUND, reEnroll.validate(Fakes.OFFICER, "nobody", "lý do"));
        assertEquals(ReEnrollFaceUseCase.Error.INVALID_FACE,
                reEnroll.execute(Fakes.OFFICER, UID, "lý do", new float[0], null, MODEL).getError());
        kyc.failOnSave = true;
        assertEquals(ReEnrollFaceUseCase.Error.SERVICE_UNAVAILABLE,
                reEnroll.execute(Fakes.OFFICER, UID, "lý do", new float[]{1f}, null, MODEL).getError());
        assertTrue("Lưu lỗi thì không được ghi audit", audit.logs.isEmpty());
    }

    @Test
    public void currentIsNullForPlaceholder() {
        kyc.records.put(UID, new KycRecord(UID, null, null, "mock", "off", Fakes.CLOCK.instant()));
        assertNull(reEnroll.current(UID));
        kyc.records.put(UID, new KycRecord(UID, new float[]{1f}, null, MODEL, "off", Fakes.CLOCK.instant()));
        assertEquals(MODEL, reEnroll.current(UID).getModelVersion());
    }
}
