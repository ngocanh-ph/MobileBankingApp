package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.OfficerProfile;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.repository.OfficerProfileRepository;
import com.example.mobilebanking.domain.usecase.customer.OfficerSelfEditUseCase;

import org.junit.Before;
import org.junit.Test;

/** Cán bộ tự sửa email và địa chỉ: kiểm tra đầu vào, phân quyền, audit trước/sau. */
public class OfficerSelfEditUseCaseTest {

    private static final class FakeProfiles implements OfficerProfileRepository {
        OfficerProfile profile;
        AuditLog lastAudit;
        boolean fail;

        @Nullable
        @Override
        public OfficerProfile find(@NonNull String uid) {
            return profile != null && profile.getUid().equals(uid) ? profile : null;
        }

        @Override
        public boolean updateContact(@NonNull String uid, @NonNull String email, @NonNull String address,
                                     @NonNull AuditLog audit) {
            if (fail) {
                throw new IllegalStateException("offline");
            }
            lastAudit = audit;
            profile = profile.withContact(email, address);
            return true;
        }
    }

    private FakeProfiles profiles;
    private OfficerSelfEditUseCase useCase;

    @Before
    public void setUp() {
        profiles = new FakeProfiles();
        profiles.profile = new OfficerProfile(Fakes.OFFICER.getId(), "Lê Minh Quân", "00128", "CN Tân Hưng",
                "0908123456", "quan.le@mavbank.vn", "21 Nguyễn Thị Thập");
        useCase = new OfficerSelfEditUseCase(profiles, Fakes.CLOCK);
    }

    @Test
    public void officerEditsEmailAndAddress_andAuditHasBeforeAndAfterOnly() {
        OfficerSelfEditUseCase.Result result = useCase.execute(Fakes.OFFICER, "quan.moi@mavbank.vn",
                "21 Nguyễn Thị Thập, P. Tân Hưng, TP. Hồ Chí Minh");
        assertTrue(result.isSuccess());
        assertEquals("quan.moi@mavbank.vn", result.getProfile().getEmail());
        assertEquals("00128", result.getProfile().getEmployeeCode());
        AuditLog log = profiles.lastAudit;
        assertEquals(AuditAction.OFFICER_SELF_EDIT, log.getAction());
        assertEquals("quan.le@mavbank.vn", log.getBefore().get("email"));
        assertEquals("quan.moi@mavbank.vn", log.getAfter().get("email"));
        assertEquals(2, log.getAfter().size());
        assertTrue(log.getId().startsWith("selfedit-" + Fakes.OFFICER.getId() + "-"));
    }

    @Test
    public void customerCannotUseOfficerProfile() {
        OfficerSelfEditUseCase.Result result = useCase.execute(Fakes.CUSTOMER_USER, "a@b.vn", "địa chỉ");
        assertFalse(result.isSuccess());
        assertEquals(OfficerSelfEditUseCase.Error.FORBIDDEN, result.getError());
        assertNull(profiles.lastAudit);
    }

    @Test
    public void invalidEmailOrAddressIsRejected() {
        assertEquals(OfficerSelfEditUseCase.Error.INVALID_EMAIL,
                useCase.execute(Fakes.OFFICER, "khong-phai-email", "địa chỉ").getError());
        assertEquals(OfficerSelfEditUseCase.Error.INVALID_ADDRESS,
                useCase.execute(Fakes.OFFICER, "quan.le@mavbank.vn", " ").getError());
    }

    @Test
    public void noChangeAndOfflineAreReported() {
        assertEquals(OfficerSelfEditUseCase.Error.NO_CHANGE,
                useCase.execute(Fakes.OFFICER, "quan.le@mavbank.vn", "21 Nguyễn Thị Thập").getError());
        profiles.fail = true;
        assertEquals(OfficerSelfEditUseCase.Error.SERVICE_UNAVAILABLE,
                useCase.execute(Fakes.OFFICER, "quan.moi@mavbank.vn", "21 Nguyễn Thị Thập").getError());
    }
}
