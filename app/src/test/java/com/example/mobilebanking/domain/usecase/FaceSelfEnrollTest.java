package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.domain.model.system.OfficerResult;
import com.example.mobilebanking.domain.usecase.face.FaceEnrollmentPermissionUseCase;
import com.example.mobilebanking.domain.usecase.face.SelfEnrollFaceUseCase;

import org.junit.Before;
import org.junit.Test;

/** Mô hình khách tự đăng ký khuôn mặt: cán bộ mở quyền, khách quét một lần, quyền tự đóng. */
public class FaceSelfEnrollTest {

    private static final String UID = Fakes.CUSTOMER_USER.getId();
    private static final String MODEL = "tflite-112-128-nchw-x2";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeAudit audit;
    private Fakes.FakeKyc kyc;
    private final java.util.List<com.example.mobilebanking.domain.model.system.Notification> sent = new java.util.ArrayList<>();
    private final com.example.mobilebanking.domain.repository.NotificationRepository notifications =
            new com.example.mobilebanking.domain.repository.NotificationRepository() {
                @androidx.annotation.NonNull
                @Override
                public androidx.lifecycle.LiveData<com.example.mobilebanking.common.Resource<
                        java.util.List<com.example.mobilebanking.domain.model.system.Notification>>> getNotifications(
                        @androidx.annotation.NonNull String ownerUid) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public void add(@androidx.annotation.NonNull String ownerUid,
                                @androidx.annotation.NonNull com.example.mobilebanking.domain.model.system.Notification n) {
                    sent.add(n);
                }

                @androidx.annotation.NonNull
                @Override
                public androidx.lifecycle.LiveData<com.example.mobilebanking.common.Resource<Boolean>> markAsRead(
                        @androidx.annotation.NonNull String ownerUid, @androidx.annotation.NonNull String id) {
                    throw new UnsupportedOperationException();
                }
            };
    private FaceEnrollmentPermissionUseCase permission;
    private SelfEnrollFaceUseCase selfEnroll;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        customers.list.add(Fakes.customer(UID, "0901234567", "079201001234", CustomerStatus.ACTIVE, KycStatus.ENROLLED));
        audit = new Fakes.FakeAudit();
        kyc = new Fakes.FakeKyc();
        permission = new FaceEnrollmentPermissionUseCase(customers, kyc, notifications, audit, Fakes.CLOCK);
        selfEnroll = new SelfEnrollFaceUseCase(kyc, audit, Fakes.CLOCK);
    }

    private AuditLog lastLog() {
        return audit.logs.get(0);
    }

    @Test
    public void noRecord_meansNotAllowed() {
        assertEquals(SelfEnrollFaceUseCase.Status.NOT_ALLOWED, selfEnroll.status(UID));
        assertFalse(selfEnroll.enroll(UID, new FaceCapture(new float[]{1f, 0f}, null, MODEL)));
    }

    @Test
    public void sendRequest_notifiesCustomerEvenWhenPermissionAlreadyOpen_andRefusesEnrolledCustomer() {
        // Quyền đã mở sẵn lúc tạo khách: setOpen không gửi lại, nhưng "Gửi yêu cầu" vẫn phải báo khách
        assertTrue(permission.setOpen(Fakes.OFFICER, UID, true).isSuccess());
        assertEquals(1, sent.size());
        assertTrue(permission.sendRequest(Fakes.OFFICER, UID).isSuccess());
        assertEquals(2, sent.size());
        assertEquals("face/enroll", sent.get(1).getDeepLink());
        assertTrue(kyc.records.get(UID).isEnrollmentOpen());

        // Quyền đang đóng: gửi yêu cầu mở quyền và báo đúng một lần
        permission.setOpen(Fakes.OFFICER, UID, false);
        sent.clear();
        assertTrue(permission.sendRequest(Fakes.OFFICER, UID).isSuccess());
        assertEquals(1, sent.size());
        assertTrue(kyc.records.get(UID).isEnrollmentOpen());

        // Khách ttự quét xong: không gửi nữa
        assertTrue(selfEnroll.enroll(UID, new FaceCapture(new float[]{1f, 0f}, null, MODEL)));
        sent.clear();
        OfficerResult<Boolean> refused = permission.sendRequest(Fakes.OFFICER, UID);
        assertFalse(refused.isSuccess());
        assertEquals(OfficerError.FACE_ALREADY_ENROLLED, refused.getError());
        assertTrue(sent.isEmpty());

        assertEquals(OfficerError.FORBIDDEN, permission.sendRequest(Fakes.CUSTOMER_USER, UID).getError());
    }

    @Test
    public void officerOpensPermission_createsPlaceholderAndAudits() {
        OfficerResult<Boolean> result = permission.setOpen(Fakes.OFFICER, UID, true);
        assertTrue(result.isSuccess());
        KycRecord record = kyc.records.get(UID);
        assertTrue(record.isEnrollmentOpen());
        assertFalse(record.hasEmbedding());
        assertEquals(SelfEnrollFaceUseCase.Status.OPEN, selfEnroll.status(UID));
        assertEquals(AuditAction.FACE_ENROLLMENT_PERMISSION, lastLog().getAction());
        assertEquals("true", lastLog().getAfter().get("open"));
        assertEquals("false", lastLog().getBefore().get("open"));
        // Khách được báo, bấm thông báo mở thẳng màn đăng ký khuôn mặt
        assertEquals(1, sent.size());
        assertEquals("face/enroll", sent.get(0).getDeepLink());
        // Mở lại khi đang mở, hoặc đóng quyền: không báo thêm
        assertTrue(permission.setOpen(Fakes.OFFICER, UID, true).isSuccess());
        assertTrue(permission.setOpen(Fakes.OFFICER, UID, false).isSuccess());
        assertEquals(1, sent.size());
    }

    @Test
    public void customerCannotOpenPermission() {
        OfficerResult<Boolean> result = permission.setOpen(Fakes.CUSTOMER_USER, UID, true);
        assertFalse(result.isSuccess());
        assertEquals(OfficerError.FORBIDDEN, result.getError());
        assertTrue(kyc.records.isEmpty());
    }

    @Test
    public void unknownCustomer_isRejected() {
        OfficerResult<Boolean> result = permission.setOpen(Fakes.OFFICER, "cus-unknown", true);
        assertEquals(OfficerError.CUSTOMER_NOT_FOUND, result.getError());
    }

    @Test
    public void selfEnroll_savesFaceAsCustomer_closesPermission_keepsIdPhotos() {
        kyc.records.put(UID, new KycRecord(UID, null, null, "mock", Fakes.OFFICER.getId(), Fakes.CLOCK.instant(),
                "front64", "back64", true));
        float[] embedding = {0.6f, 0.8f};
        assertTrue(selfEnroll.enroll(UID, new FaceCapture(embedding, "jpeg64", MODEL)));

        KycRecord saved = kyc.records.get(UID);
        assertArrayEquals(embedding, saved.getEmbedding(), 0f);
        assertEquals("jpeg64", saved.getFaceJpegBase64());
        assertEquals(MODEL, saved.getModelVersion());
        assertEquals(UID, saved.getEnrolledBy());
        assertFalse(saved.isEnrollmentOpen());
        assertEquals("front64", saved.getIdFrontBase64());
        assertEquals("back64", saved.getIdBackBase64());
        assertEquals(SelfEnrollFaceUseCase.Status.ENROLLED, selfEnroll.status(UID));

        AuditLog log = lastLog();
        assertEquals(AuditAction.SELF_ENROLL_FACE, log.getAction());
        assertEquals(2, log.getAfter().size());
        assertTrue(log.getBefore().isEmpty());
        assertFalse(log.getAfter().toString().contains("jpeg64"));
    }

    @Test
    public void secondEnrollWithoutNewPermission_isRejected() {
        kyc.records.put(UID, new KycRecord(UID, null, null, "mock", Fakes.OFFICER.getId(), Fakes.CLOCK.instant(),
                null, null, true));
        assertTrue(selfEnroll.enroll(UID, new FaceCapture(new float[]{1f, 0f}, null, MODEL)));
        assertFalse(selfEnroll.enroll(UID, new FaceCapture(new float[]{0f, 1f}, null, MODEL)));
        assertArrayEquals(new float[]{1f, 0f}, kyc.records.get(UID).getEmbedding(), 0f);
    }

    @Test
    public void officerReopen_letsAnEnrolledCustomerRescan_withoutTouchingTheOldVector() {
        kyc.records.put(UID, new KycRecord(UID, new float[]{1f, 0f}, null, MODEL, UID, Fakes.CLOCK.instant()));
        assertTrue(permission.setOpen(Fakes.OFFICER, UID, true).isSuccess());
        KycRecord reopened = kyc.records.get(UID);
        assertTrue(reopened.isEnrollmentOpen());
        assertArrayEquals(new float[]{1f, 0f}, reopened.getEmbedding(), 0f);
        assertEquals(UID, reopened.getEnrolledBy());
        assertEquals(SelfEnrollFaceUseCase.Status.OPEN, selfEnroll.status(UID));
    }

    @Test
    public void saveFailure_keepsPermissionOpenSoCustomerCanRetry() {
        kyc.records.put(UID, new KycRecord(UID, null, null, "mock", Fakes.OFFICER.getId(), Fakes.CLOCK.instant(),
                null, null, true));
        kyc.failOnSave = true;
        assertFalse(selfEnroll.enroll(UID, new FaceCapture(new float[]{1f, 0f}, null, MODEL)));
        kyc.failOnSave = false;
        assertTrue(kyc.records.get(UID).isEnrollmentOpen());
        assertTrue(selfEnroll.enroll(UID, new FaceCapture(new float[]{1f, 0f}, null, MODEL)));
    }

    @Test
    public void readFailure_isReportedAsUnavailable() {
        kyc.failOnFind = true;
        assertEquals(SelfEnrollFaceUseCase.Status.UNAVAILABLE, selfEnroll.status(UID));
        assertNotNull(selfEnroll);
    }

    @Test
    public void closingAnAlreadyClosedPermission_writesNoAudit() {
        kyc.records.put(UID, new KycRecord(UID, new float[]{1f, 0f}, null, MODEL, UID, Fakes.CLOCK.instant()));
        assertTrue(permission.setOpen(Fakes.OFFICER, UID, false).isSuccess());
        assertTrue(audit.logs.isEmpty());
    }
}
