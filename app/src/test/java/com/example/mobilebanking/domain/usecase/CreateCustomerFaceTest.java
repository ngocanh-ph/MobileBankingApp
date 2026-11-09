package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.IdPhotos;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.OfficerResult;
import com.example.mobilebanking.domain.usecase.customer.CreateCustomerUseCase;

import org.junit.Before;
import org.junit.Test;

import java.util.Random;

/** Bước 3 "Khuôn mặt" của tạo khách (Khối 12 pha B vòng 2): ghi kyc đầy đủ, hoặc "đăng ký sau" thì khách chưa có mặt. */
public class CreateCustomerFaceTest {

    private static final String MODEL = "tflite-112-128-nchw-x2";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeKyc kyc;
    private Fakes.FakeAudit audit;
    private CreateCustomerUseCase useCase;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        kyc = new Fakes.FakeKyc();
        audit = new Fakes.FakeAudit();
        useCase = new CreateCustomerUseCase(customers, kyc, audit, Fakes.CLOCK, new Random(3));
    }

    private AuditLog enrollLog() {
        for (AuditLog log : audit.logs) {
            if (log.getAction() == AuditAction.ENROLL_KYC) {
                return log;
            }
        }
        throw new AssertionError("Thiếu ENROLL_KYC");
    }

    @Test
    public void withFace_writesFullKycForTheNewUid() {
        float[] embedding = {0.6f, 0.8f};
        OfficerResult<CreateCustomerUseCase.Created> result = useCase.execute(Fakes.OFFICER,
                Fakes.draft("0911111111", "079300000001"), new FaceCapture(embedding, "jpeg64", MODEL));
        assertTrue(result.isSuccess());
        assertTrue(result.getValue().isFaceEnrolled());
        String uid = result.getValue().getCustomer().getUid();
        KycRecord record = kyc.records.get(uid);
        assertArrayEquals(embedding, record.getEmbedding(), 0f);
        assertEquals("jpeg64", record.getFaceJpegBase64());
        assertEquals(MODEL, record.getModelVersion());
        assertEquals(Fakes.OFFICER.getId(), record.getEnrolledBy());
        assertEquals(Fakes.CLOCK.instant(), record.getEnrolledAt());
        assertEquals("ENROLLED", enrollLog().getAfter().get("face"));
        assertEquals(MODEL, enrollLog().getAfter().get("modelVersion"));
    }

    @Test
    public void withFaceAndIdPhotos_writesBothSidesIntoKyc() {
        OfficerResult<CreateCustomerUseCase.Created> result = useCase.execute(Fakes.OFFICER,
                Fakes.draft("0955555555", "079300000005"), new FaceCapture(new float[]{0.6f, 0.8f}, "jpeg64", MODEL),
                new IdPhotos("front64", "back64"));
        assertTrue(result.isSuccess());
        KycRecord record = kyc.records.get(result.getValue().getCustomer().getUid());
        assertEquals("front64", record.getIdFrontBase64());
        assertEquals("back64", record.getIdBackBase64());
        assertTrue(record.hasEmbedding());
        assertEquals("STORED", enrollLog().getAfter().get("idPhotos"));
    }

    @Test
    public void skippedFaceLater_stillKeepsIdPhotosOnAPlaceholderRecord() {
        OfficerResult<CreateCustomerUseCase.Created> result = useCase.execute(Fakes.OFFICER,
                Fakes.draft("0966666666", "079300000006"), null, new IdPhotos("front64", "back64"));
        assertTrue(result.isSuccess());
        assertFalse(result.getValue().isFaceEnrolled());
        KycRecord record = kyc.records.get(result.getValue().getCustomer().getUid());
        assertFalse(record.hasEmbedding());
        assertTrue(record.hasIdPhotos());
        assertEquals("NOT_ENROLLED", enrollLog().getAfter().get("face"));
        assertEquals("STORED", enrollLog().getAfter().get("idPhotos"));
    }

    @Test
    public void withoutIdPhotos_auditSaysNotStored() {
        useCase.execute(Fakes.OFFICER, Fakes.draft("0977777777", "079300000007"),
                new FaceCapture(new float[]{1f}, null, MODEL));
        assertEquals("NOT_STORED", enrollLog().getAfter().get("idPhotos"));
    }

    @Test
    public void auditNeverContainsIdPhotos() {
        useCase.execute(Fakes.OFFICER, Fakes.draft("0988888888", "079300000008"), null,
                new IdPhotos("FRONT-SECRET", "BACK-SECRET"));
        for (AuditLog log : audit.logs) {
            assertFalse(log.getAfter().toString().contains("SECRET"));
            assertFalse(log.getBefore().toString().contains("SECRET"));
        }
    }

    @Test
    public void skippedLater_createsCustomerWithoutKycVectorButOpensSelfEnrollment() {
        OfficerResult<CreateCustomerUseCase.Created> result = useCase.execute(Fakes.OFFICER,
                Fakes.draft("0922222222", "079300000002"), null);
        assertTrue(result.isSuccess());
        assertFalse(result.getValue().isFaceEnrolled());
        KycRecord placeholder = kyc.records.get(result.getValue().getCustomer().getUid());
        assertFalse(placeholder.hasEmbedding());
        assertTrue(placeholder.isEnrollmentOpen());
        assertEquals("NOT_ENROLLED", enrollLog().getAfter().get("face"));
        assertFalse(enrollLog().getAfter().containsKey("modelVersion"));
    }

    @Test
    public void kycWriteFailure_keepsTheCustomerButMarksFaceNotEnrolled() {
        kyc.failOnSave = true;
        OfficerResult<CreateCustomerUseCase.Created> result = useCase.execute(Fakes.OFFICER,
                Fakes.draft("0933333333", "079300000003"), new FaceCapture(new float[]{1f}, null, MODEL));
        assertTrue(result.isSuccess());
        assertFalse(result.getValue().isFaceEnrolled());
        assertEquals("NOT_ENROLLED", enrollLog().getAfter().get("face"));
    }

    @Test
    public void auditNeverContainsVectorOrImage() {
        useCase.execute(Fakes.OFFICER, Fakes.draft("0944444444", "079300000004"),
                new FaceCapture(new float[]{1f, 0f}, "jpeg64", MODEL));
        for (AuditLog log : audit.logs) {
            for (String key : log.getAfter().keySet()) {
                assertFalse(key.contains("embedding") || key.contains("jpeg"));
            }
            for (String value : log.getAfter().values()) {
                assertFalse(value.contains("jpeg64"));
            }
        }
    }

    @Test
    public void duplicatePhone_writesNoKyc() {
        useCase.execute(Fakes.OFFICER, Fakes.draft("0955555555", "079300000005"), null);
        // Khách đầu tiên giờ có bản ghi giữ chỗ mở quyền tự quét; lần trùng SĐT không được ghi thêm gì
        assertEquals(1, kyc.records.size());
        OfficerResult<CreateCustomerUseCase.Created> second = useCase.execute(Fakes.OFFICER,
                Fakes.draft("0955555555", "079300000006"), new FaceCapture(new float[]{1f}, null, MODEL));
        assertFalse(second.isSuccess());
        assertEquals(1, kyc.records.size());
    }
}
