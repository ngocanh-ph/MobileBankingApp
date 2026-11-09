package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.data.InMemoryCredentialStore;
import com.example.mobilebanking.data.InMemoryDeviceRepository;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.Beneficiary;
import com.example.mobilebanking.domain.model.account.BeneficiaryBook;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.Device;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.rules.LimitPolicy;
import com.example.mobilebanking.domain.rules.PasswordPolicy;
import com.example.mobilebanking.domain.rules.SecretHasher;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.domain.usecase.account.UpdateLimitsUseCase;
import com.example.mobilebanking.domain.usecase.customer.UpdateProfileUseCase;
import com.example.mobilebanking.domain.usecase.security.ChangePasswordUseCase;
import com.example.mobilebanking.domain.usecase.security.RemoveDeviceUseCase;

import org.junit.Before;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Khối 8b: mật khẩu, hạn mức, thiết bị, Smart OTP, danh bạ người nhận, hồ sơ cá nhân. */
public class SettingsUseCasesTest {

    private static final String UID = "cus-0901234567";
    private static final String CHECKING = "3344345334";
    private final Policy policy = Policy.simulatedDefault();

    private Fakes.FakeAudit audit;

    @Before
    public void setUp() {
        audit = new Fakes.FakeAudit();
    }

    // ---------------------------------------------------------------- PasswordPolicy

    @Test
    public void passwordPolicy_reportsEachMissingRule() {
        assertEquals(java.util.EnumSet.allOf(PasswordPolicy.Rule.class),
                PasswordPolicy.unmet("", "")); // rỗng và trùng mật khẩu cũ (cũng rỗng)
        assertTrue(PasswordPolicy.unmet("Mav@2026x", null).isEmpty());
        assertTrue(PasswordPolicy.unmet("Ab1!", null).contains(PasswordPolicy.Rule.MIN_LENGTH));
        // Figma V3: từ 8 đến 20 ký tự
        assertTrue(PasswordPolicy.unmet("Mav@2026" + "x".repeat(12), null).isEmpty());  // đúng 20
        assertTrue(PasswordPolicy.unmet("Mav@2026" + "x".repeat(13), null).contains(PasswordPolicy.Rule.MIN_LENGTH));
        assertTrue(PasswordPolicy.unmet("mav@2026x", null).contains(PasswordPolicy.Rule.UPPER_AND_LOWER));
        assertTrue(PasswordPolicy.unmet("MAV@2026X", null).contains(PasswordPolicy.Rule.UPPER_AND_LOWER));
        assertTrue(PasswordPolicy.unmet("Mav@abcdx", null).contains(PasswordPolicy.Rule.DIGIT));
        assertTrue(PasswordPolicy.unmet("Mav20260x", null).contains(PasswordPolicy.Rule.SPECIAL));
        assertEquals(java.util.EnumSet.of(PasswordPolicy.Rule.DIFFERENT_FROM_OLD),
                PasswordPolicy.unmet("Mav@2026x", "Mav@2026x"));
    }

    @Test
    public void passwordPolicy_whitespaceIsNotASpecialCharacter_andVietnameseLettersCount() {
        assertTrue(PasswordPolicy.unmet("Mav 20260x", null).contains(PasswordPolicy.Rule.SPECIAL));
        assertTrue(PasswordPolicy.isValid("Mật@khẩu1Đ", null)); // chữ hoa Đ, thường, số, đặc biệt
    }

    @Test
    public void passwordPolicy_strengthCountsSatisfiedGroups() {
        assertEquals(0, PasswordPolicy.strength(""));
        assertEquals(0, PasswordPolicy.strength(null));
        assertEquals(0, PasswordPolicy.strength("abc"));
        assertEquals(1, PasswordPolicy.strength("abcdefgh"));
        assertEquals(2, PasswordPolicy.strength("abcdefgh1"));
        assertEquals(3, PasswordPolicy.strength("Abcdefgh1"));
        assertEquals(4, PasswordPolicy.strength("Abcdefg1!"));
    }

    // ---------------------------------------------------------------- ChangePasswordUseCase

    private ChangePasswordUseCase changePassword(InMemoryCredentialStore store) {
        return new ChangePasswordUseCase(store, audit, Fakes.CLOCK);
    }

    @Test
    public void changePassword_checksOldPasswordFirst() {
        InMemoryCredentialStore store = new InMemoryCredentialStore();
        store.register(UID, "Mav@12345", false);
        ChangePasswordUseCase.Result wrong = changePassword(store).execute(UID, "sai-mat-khau", "Moi@2026abc");
        assertEquals(ChangePasswordUseCase.Error.WRONG_OLD_PASSWORD, wrong.getError());
        assertTrue(store.verify(UID, "Mav@12345")); // không đổi gì
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void changePassword_rejectsWeakAndSameAsOld() {
        InMemoryCredentialStore store = new InMemoryCredentialStore();
        store.register(UID, "Mav@12345", false);
        ChangePasswordUseCase.Result weak = changePassword(store).execute(UID, "Mav@12345", "yeu");
        assertEquals(ChangePasswordUseCase.Error.WEAK_PASSWORD, weak.getError());
        assertTrue(weak.getUnmet().contains(PasswordPolicy.Rule.MIN_LENGTH));
        ChangePasswordUseCase.Result same = changePassword(store).execute(UID, "Mav@12345", "Mav@12345");
        assertEquals(ChangePasswordUseCase.Error.SAME_AS_OLD, same.getError());
        assertTrue(store.verify(UID, "Mav@12345"));
    }

    @Test
    public void changePassword_success_storesOnlyAHash_andWritesAuditWithoutPassword() {
        InMemoryCredentialStore store = new InMemoryCredentialStore();
        store.register(UID, "Mav@12345", false);
        ChangePasswordUseCase.Result ok = changePassword(store).execute(UID, "Mav@12345", "Moi@2026abc");
        assertTrue(ok.isSuccess());
        assertTrue(store.verify(UID, "Moi@2026abc"));
        assertFalse(store.verify(UID, "Mav@12345"));
        assertEquals(1, audit.logs.size());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.CHANGE_PASSWORD, log.getAction());
        assertFalse(log.getAfter().toString().contains("Moi@2026abc"));
        assertFalse(log.getBefore().toString().contains("Mav@12345"));
    }

    @Test
    public void changePassword_unknownUser() {
        assertEquals(ChangePasswordUseCase.Error.UNKNOWN_USER,
                changePassword(new InMemoryCredentialStore()).execute("ai-do", "a", "Moi@2026abc").getError());
    }

    @Test
    public void tempPasswordCustomer_mustChangeOnFirstLogin_andFlagClearsAfterChange() {
        InMemoryCredentialStore store = new InMemoryCredentialStore();
        store.register("cus-new", "Tmp#Pass1234", true); // mật khẩu tạm do cán bộ cấp
        ChangePasswordUseCase useCase = changePassword(store);
        assertTrue(useCase.mustChange("cus-new"));
        assertTrue(store.verify("cus-new", "Tmp#Pass1234"));

        assertFalse(useCase.execute("cus-new", "Tmp#Pass1234", "Tmp#Pass1234").isSuccess()); // không được giữ mật khẩu tạm
        assertTrue(useCase.mustChange("cus-new"));
        assertTrue(useCase.execute("cus-new", "Tmp#Pass1234", "Rieng@2026xy").isSuccess());
        assertFalse(useCase.mustChange("cus-new"));
        assertFalse(store.verify("cus-new", "Tmp#Pass1234"));
    }

    @Test
    public void forcedChange_doesNotAskOldPassword_butRejectsWeakAndTempPassword() {
        InMemoryCredentialStore store = new InMemoryCredentialStore();
        store.register("cus-new", "Tmp#Pass1234", true);
        ChangePasswordUseCase useCase = changePassword(store);

        assertEquals(ChangePasswordUseCase.Error.WEAK_PASSWORD, useCase.executeForced("cus-new", "yeu").getError());
        assertEquals(ChangePasswordUseCase.Error.SAME_AS_OLD,
                useCase.executeForced("cus-new", "Tmp#Pass1234").getError());
        assertTrue(useCase.mustChange("cus-new"));

        assertTrue(useCase.executeForced("cus-new", "Rieng@2026xy").isSuccess());
        assertFalse(useCase.mustChange("cus-new"));
        assertTrue(store.verify("cus-new", "Rieng@2026xy"));
        assertFalse(store.verify("cus-new", "Tmp#Pass1234"));
    }

    @Test
    public void forcedChange_isRefusedWhenAccountIsNotFlagged() {
        InMemoryCredentialStore store = new InMemoryCredentialStore();
        store.register(UID, "Mav@12345", false);
        assertEquals(ChangePasswordUseCase.Error.UNKNOWN_USER,
                changePassword(store).executeForced(UID, "Moi@2026abc").getError());
        assertTrue(store.verify(UID, "Mav@12345"));
    }

    @Test
    public void seededCustomer_doesNotHaveToChangePassword() {
        InMemoryCredentialStore store = new InMemoryCredentialStore();
        store.register(UID, "Mav@12345", false);
        assertFalse(changePassword(store).mustChange(UID));
    }

    // ---------------------------------------------------------------- LimitPolicy

    @Test
    public void limitPolicy_rejectsZeroNegativeBelowMinimum() {
        assertEquals(LimitPolicy.Error.NOT_POSITIVE, LimitPolicy.validate(0, 10_000_000L, policy));
        assertEquals(LimitPolicy.Error.NOT_POSITIVE, LimitPolicy.validate(-5, 10_000_000L, policy));
        assertEquals(LimitPolicy.Error.NOT_POSITIVE, LimitPolicy.validate(5_000_000L, 0, policy));
        assertEquals(LimitPolicy.Error.BELOW_MINIMUM, LimitPolicy.validate(999_999L, 5_000_000L, policy));
        assertNull(LimitPolicy.validate(LimitPolicy.MIN_LIMIT, LimitPolicy.MIN_LIMIT, policy));
    }

    @Test
    public void limitPolicy_neverExceedsPolicyDefaults() {
        assertNull(LimitPolicy.validate(500_000_000L, 1_000_000_000L, policy)); // đúng mức mặc định
        assertEquals(LimitPolicy.Error.EXCEEDS_POLICY_PER_TXN,
                LimitPolicy.validate(500_000_001L, 1_000_000_000L, policy));
        assertEquals(LimitPolicy.Error.EXCEEDS_POLICY_DAILY,
                LimitPolicy.validate(500_000_000L, 1_000_000_001L, policy));
        assertEquals(LimitPolicy.Error.PER_TXN_ABOVE_DAILY, LimitPolicy.validate(30_000_000L, 20_000_000L, policy));
    }

    // ---------------------------------------------------------------- UpdateLimitsUseCase

    private Fakes.FakeAccounts accounts() {
        Fakes.FakeAccounts store = new Fakes.FakeAccounts();
        store.saveAccount(Account.checking(CHECKING, UID, "Thanh toán chính", 100_000_000L));
        store.saveAccount(Account.saving("5566001122", UID, "Tiết kiệm", 10_000_000L, 5.2, 6,
                java.time.LocalDate.of(2027, 4, 17)));
        return store;
    }

    @Test
    public void updateLimits_needsSmartOtp_andChangesNothingWithoutIt() {
        Fakes.FakeAccounts store = accounts();
        UpdateLimitsUseCase useCase = new UpdateLimitsUseCase(store, audit, Fakes.CLOCK);
        UpdateLimitsUseCase.Result result = useCase.execute(UID, CHECKING, 20_000_000L, 50_000_000L, policy, false);
        assertEquals(UpdateLimitsUseCase.Error.OTP_REQUIRED, result.getError());
        assertEquals(Account.DEFAULT_PER_TXN_LIMIT, store.findAccount(CHECKING).getPerTxnLimit());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void updateLimits_appliesAndTransferLimitRuleUsesExactlyThoseLimits() {
        Fakes.FakeAccounts store = accounts();
        UpdateLimitsUseCase useCase = new UpdateLimitsUseCase(store, audit, Fakes.CLOCK);
        UpdateLimitsUseCase.Result result = useCase.execute(UID, CHECKING, 20_000_000L, 30_000_000L, policy, true);
        assertTrue(result.isSuccess());
        Account updated = store.findAccount(CHECKING);
        assertEquals(20_000_000L, updated.getPerTxnLimit());
        assertEquals(30_000_000L, updated.getDailyLimit());

        TransferLimitRule rule = new TransferLimitRule(policy);
        assertTrue(rule.validate(updated, 20_000_000L, 0, false, Fakes.TODAY).isValid());
        assertEquals(ValidationResult.Code.EXCEEDS_PER_TXN_LIMIT,
                rule.validate(updated, 20_000_001L, 0, false, Fakes.TODAY).getCode());
        // Hạn mức ngày: đã dùng 20 triệu thì còn 10 triệu
        Account used = updated.afterDebit(20_000_000L, 0, Fakes.TODAY);
        assertTrue(rule.validate(used, 10_000_000L, 0, false, Fakes.TODAY).isValid());
        assertEquals(ValidationResult.Code.EXCEEDS_DAILY_LIMIT,
                rule.validate(used, 10_000_001L, 0, false, Fakes.TODAY).getCode());
    }

    @Test
    public void updateLimits_rejectsInvalidValues_otherUsersAndNonCheckingAccounts() {
        Fakes.FakeAccounts store = accounts();
        UpdateLimitsUseCase useCase = new UpdateLimitsUseCase(store, audit, Fakes.CLOCK);
        UpdateLimitsUseCase.Result tooHigh = useCase.execute(UID, CHECKING, 600_000_000L, 700_000_000L, policy, true);
        assertEquals(UpdateLimitsUseCase.Error.INVALID_LIMIT, tooHigh.getError());
        assertEquals(LimitPolicy.Error.EXCEEDS_POLICY_PER_TXN, tooHigh.getLimitError());
        assertEquals(UpdateLimitsUseCase.Error.INVALID_LIMIT,
                useCase.execute(UID, CHECKING, 0, 10_000_000L, policy, true).getError());
        assertEquals(UpdateLimitsUseCase.Error.NOT_FOUND,
                useCase.execute("cus-other", CHECKING, 5_000_000L, 10_000_000L, policy, true).getError());
        assertEquals(UpdateLimitsUseCase.Error.NOT_CHECKING_ACCOUNT,
                useCase.execute(UID, "5566001122", 5_000_000L, 10_000_000L, policy, true).getError());
        assertEquals(Account.DEFAULT_PER_TXN_LIMIT, store.findAccount(CHECKING).getPerTxnLimit());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void updateLimits_writesAuditWithBeforeAndAfter() {
        Fakes.FakeAccounts store = accounts();
        new UpdateLimitsUseCase(store, audit, Fakes.CLOCK).execute(UID, CHECKING, 20_000_000L, 30_000_000L, policy, true);
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.UPDATE_LIMITS, log.getAction());
        assertEquals(UID, log.getActorUid());
        assertEquals(CHECKING, log.getTargetId());
        assertEquals("500000000", log.getBefore().get("perTxnLimit"));
        assertEquals("20000000", log.getAfter().get("perTxnLimit"));
    }

    // ---------------------------------------------------------------- Thiết bị

    private InMemoryDeviceRepository devices() {
        InMemoryDeviceRepository repo = new InMemoryDeviceRepository("dev-this", "Samsung Galaxy A54", "TP.HCM",
                Fakes.CLOCK);
        repo.seed(UID, new Device("dev-pixel", "Google Pixel 7", "Hà Nội", Instant.parse("2026-10-06T14:14:00Z"), false));
        repo.seed(UID, new Device("dev-xiaomi", "Xiaomi Redmi Note 12", "Đà Nẵng",
                Instant.parse("2026-09-28T02:02:00Z"), false));
        return repo;
    }

    @Test
    public void devices_currentFirstAndLabelled_othersByRecency() {
        List<Device> list = devices().getDevices(UID);
        assertEquals(3, list.size());
        assertTrue(list.get(0).isCurrent());
        assertEquals("Samsung Galaxy A54", list.get(0).getName());
        assertEquals(Fakes.CLOCK.instant(), list.get(0).getLastActiveAt());
        assertEquals("dev-pixel", list.get(1).getId());
        assertEquals("dev-xiaomi", list.get(2).getId());
        assertFalse(list.get(1).isCurrent());
    }

    @Test
    public void devices_currentCannotBeRemoved() {
        InMemoryDeviceRepository repo = devices();
        RemoveDeviceUseCase useCase = new RemoveDeviceUseCase(repo, audit, Fakes.CLOCK);
        assertEquals(DeviceRepository.RemoveResult.CURRENT_DEVICE, useCase.execute(UID, "dev-this"));
        assertEquals(3, repo.getDevices(UID).size());
        assertTrue(repo.isTrusted(UID, "dev-this"));
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void devices_removingAnotherDeviceMakesItReverifyNextTime() {
        InMemoryDeviceRepository repo = devices();
        RemoveDeviceUseCase useCase = new RemoveDeviceUseCase(repo, audit, Fakes.CLOCK);
        assertTrue(repo.isTrusted(UID, "dev-pixel"));
        assertEquals(DeviceRepository.RemoveResult.REMOVED, useCase.execute(UID, "dev-pixel"));
        assertFalse(repo.isTrusted(UID, "dev-pixel")); // lần sau phải xác thực OTP lại
        assertEquals(2, repo.getDevices(UID).size());
        assertEquals(AuditAction.REMOVE_DEVICE, audit.logs.get(0).getAction());
        assertEquals(DeviceRepository.RemoveResult.NOT_FOUND, useCase.execute(UID, "dev-pixel"));

        repo.trust(UID, new Device("dev-pixel", "Google Pixel 7", "Hà Nội", Fakes.CLOCK.instant(), false));
        assertTrue(repo.isTrusted(UID, "dev-pixel"));
    }

    // ---------------------------------------------------------------- Smart OTP

    // Smart OTP (SmartOtpManager, TOTP, khóa tạm): xem SmartOtpManagerTest, TotpTest, LockoutPolicyTest.

    // ---------------------------------------------------------------- Danh bạ

    private static final Instant NOW = Instant.parse("2026-10-17T03:00:00Z");

    private BeneficiaryBook book() {
        return new BeneficiaryBook(Arrays.asList(
                new Beneficiary("b1", "MAV", "1122334455", "Trần Minh Khoa", NOW),
                new Beneficiary("b2", "VCB", "998877665544", "Lê Thu Hà", NOW)));
    }

    @Test
    public void beneficiaryBook_addsVerifiedRecipient_withOptionalAlias() {
        BeneficiaryBook book = book();
        assertEquals(BeneficiaryBook.AddResult.ADDED, book.add("MB", "556677889900", "Phạm Khánh Linh", "Linh bạn", NOW));
        assertEquals(3, book.list().size());
        Beneficiary added = book.lastAdded();
        assertEquals("b3", added.getId());
        assertEquals("Linh bạn", added.getLabel());
        assertEquals("Phạm Khánh Linh", added.getName());
        assertEquals("Phạm Khánh Linh", new BeneficiaryBook(Collections.<Beneficiary>emptyList())
                .list().isEmpty() ? "Phạm Khánh Linh" : "");
    }

    @Test
    public void beneficiaryBook_noDuplicateBankAndAccount_butSameNumberOtherBankIsAllowed() {
        BeneficiaryBook book = book();
        assertEquals(BeneficiaryBook.AddResult.DUPLICATE, book.add("MAV", "1122334455", "Trần Minh Khoa", "", NOW));
        assertEquals(BeneficiaryBook.AddResult.ADDED, book.add("TCB", "1122334455", "Người Khác", "", NOW));
        assertEquals(3, book.list().size());
    }

    @Test
    public void beneficiaryBook_rejectsUnverifiedOrMalformedRecipients() {
        BeneficiaryBook book = book();
        assertEquals(BeneficiaryBook.AddResult.INVALID, book.add("MAV", "1122334455", "", "", NOW)); // chưa tra cứu tên
        assertEquals(BeneficiaryBook.AddResult.INVALID, book.add("", "1234567890", "A", "", NOW));
        assertEquals(BeneficiaryBook.AddResult.INVALID, book.add("MAV", "12ab", "A", "", NOW));
        assertEquals(2, book.list().size());
    }

    @Test
    public void beneficiaryBook_removeAndIdsKeepIncreasing() {
        BeneficiaryBook book = book();
        assertTrue(book.remove("b1"));
        assertFalse(book.remove("b1"));
        assertEquals(1, book.list().size());
        book.add("MB", "556677889900", "Phạm Khánh Linh", "", NOW);
        assertEquals("b3", book.lastAdded().getId()); // id không tái sử dụng
        assertEquals(2, book.list().size());
        assertEquals("", book.lastAdded().getAlias());
        assertEquals("Phạm Khánh Linh", book.lastAdded().getLabel());
    }

    // ---------------------------------------------------------------- Hồ sơ cá nhân

    private static final String OFFICER = "off-officer01";

    private Fakes.FakeCustomers customers() {
        Fakes.FakeCustomers repo = new Fakes.FakeCustomers();
        repo.list.add(new Customer(UID, "0012345", "Phạm Ngọc Anh", "079201001234", "0901234567",
                java.time.LocalDate.of(2005, 11, 25), "Quận 7, TP.HCM", "anh.pham@email.com",
                com.example.mobilebanking.domain.model.customer.CustomerStatus.ACTIVE,
                com.example.mobilebanking.domain.model.customer.KycStatus.ENROLLED, NOW, "off-officer01"));
        return repo;
    }

    private static final String OFFICER_NAME = "off-officer01";

    @Test
    public void profile_onlyPhoneEmailAndAddressAreEditable() {
        assertEquals(Arrays.asList(UpdateProfileUseCase.EditableField.PHONE, UpdateProfileUseCase.EditableField.EMAIL,
                UpdateProfileUseCase.EditableField.ADDRESS), UpdateProfileUseCase.EDITABLE_FIELDS);
    }

    @Test
    public void profile_customerCannotCallIt() {
        Fakes.FakeCustomers repo = customers();
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK);
        assertEquals(UpdateProfileUseCase.Error.FORBIDDEN, useCase.execute(Fakes.CUSTOMER_USER, UID, "0901234567",
                "moi@email.com", "Quận 1", "Khách yêu cầu").getError());
        assertEquals("anh.pham@email.com", repo.findByUid(UID).getEmail());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void profile_noChangeIsReportedBeforeAskingForReason() {
        Fakes.FakeCustomers repo = customers();
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK);
        assertEquals(UpdateProfileUseCase.Error.NO_CHANGE, useCase.execute(Fakes.OFFICER, UID, "0901234567",
                "anh.pham@email.com", "Quận 7, TP.HCM", "").getError());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void profile_reasonIsRequired() {
        Fakes.FakeCustomers repo = customers();
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK);
        assertEquals(UpdateProfileUseCase.Error.REASON_REQUIRED,
                useCase.execute(Fakes.OFFICER, UID, "0901234567", "moi@email.com", "Quận 1", "   ").getError());
        assertEquals(UpdateProfileUseCase.Error.REASON_REQUIRED,
                useCase.execute(Fakes.OFFICER, UID, "0901234567", "moi@email.com", "Quận 1", null).getError());
        String tooLong = new String(new char[UpdateProfileUseCase.MAX_REASON_LENGTH + 1]).replace('\0', 'a');
        assertEquals(UpdateProfileUseCase.Error.REASON_TOO_LONG,
                useCase.execute(Fakes.OFFICER, UID, "0901234567", "moi@email.com", "Quận 1", tooLong).getError());
        assertEquals("anh.pham@email.com", repo.findByUid(UID).getEmail());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void profile_updateKeepsLockedFieldsUntouched_andWritesEditCustomerAudit() {
        Fakes.FakeCustomers repo = customers();
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK);
        UpdateProfileUseCase.Result result = useCase.execute(Fakes.OFFICER, UID, " 0912 345 678 ",
                " moi@email.com ", "  45  Lê Lợi,  Q.1 ", "  Khách đổi số   tại quầy ");
        assertTrue(result.isSuccess());
        Customer after = repo.findByUid(UID);
        assertEquals("0912345678", after.getPhone());
        assertEquals("moi@email.com", after.getEmail());
        assertEquals("45 Lê Lợi, Q.1", after.getAddress());
        assertEquals("Phạm Ngọc Anh", after.getFullName());
        assertEquals("079201001234", after.getNationalId());
        assertEquals(java.time.LocalDate.of(2005, 11, 25), after.getDateOfBirth());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.EDIT_CUSTOMER, log.getAction());
        assertEquals(OFFICER_NAME, log.getActorUid());
        assertEquals(UID, log.getTargetId());
        assertEquals("0901234567", log.getBefore().get("phone"));
        assertEquals("0912345678", log.getAfter().get("phone"));
        assertEquals("anh.pham@email.com", log.getBefore().get("email"));
        assertEquals("moi@email.com", log.getAfter().get("email"));
        assertEquals("Khách đổi số tại quầy", log.getAfter().get("reason"));
    }

    @Test
    public void profile_phoneChangeRevokesTrustOfEveryDeviceAndAlertsCustomer() {
        Fakes.FakeCustomers repo = customers();
        int[] revoked = {0};
        java.util.List<String> alerts = new java.util.ArrayList<>();
        DeviceRepository devices = new InMemoryDeviceRepository("dev-now", "Pixel", "", Fakes.CLOCK) {
            @Override
            public void revokeAllTrust(@androidx.annotation.NonNull String userId) {
                assertEquals(UID, userId);
                revoked[0]++;
            }
        };
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK, devices,
                (userId, title, body) -> alerts.add(userId));
        assertTrue(useCase.execute(Fakes.OFFICER, UID, "0912345678", "anh.pham@email.com", "Quận 7, TP.HCM",
                "Khách đổi số").isSuccess());
        assertEquals(1, revoked[0]);
        assertEquals(Collections.singletonList(UID), alerts);
    }

    @Test
    public void profile_emailOnlyChangeKeepsDevicesTrusted() {
        Fakes.FakeCustomers repo = customers();
        int[] revoked = {0};
        DeviceRepository devices = new InMemoryDeviceRepository("dev-now", "Pixel", "", Fakes.CLOCK) {
            @Override
            public void revokeAllTrust(@androidx.annotation.NonNull String userId) {
                revoked[0]++;
            }
        };
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK, devices,
                (userId, title, body) -> revoked[0] += 10);
        assertTrue(useCase.execute(Fakes.OFFICER, UID, "0901234567", "moi@email.com", "Quận 7, TP.HCM",
                "Đổi email").isSuccess());
        assertEquals(0, revoked[0]);
    }

    @Test
    public void profile_auditHoldsOnlyTheFieldsThatChanged() {
        Fakes.FakeCustomers repo = customers();
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK);
        assertTrue(useCase.execute(Fakes.OFFICER, UID, "0901234567", "anh.pham@email.com", "Quận 1",
                "Khách dọn nhà").isSuccess());
        AuditLog log = audit.logs.get(0);
        assertEquals(java.util.Collections.singleton("address"), log.getBefore().keySet());
        assertEquals("Quận 7, TP.HCM", log.getBefore().get("address"));
        assertEquals("Quận 1", log.getAfter().get("address"));
    }

    @Test
    public void profile_rejectsBadInputDuplicatePhoneAndNoChange() {
        Fakes.FakeCustomers repo = customers();
        repo.list.add(Fakes.customer("cus-other", "0922222222", "079305007777",
                com.example.mobilebanking.domain.model.customer.CustomerStatus.ACTIVE,
                com.example.mobilebanking.domain.model.customer.KycStatus.ENROLLED));
        UpdateProfileUseCase useCase = new UpdateProfileUseCase(repo, audit, Fakes.CLOCK);
        assertEquals(UpdateProfileUseCase.Error.INVALID_PHONE,
                useCase.execute(Fakes.OFFICER, UID, "123", "a@b.co", "x", "Lý do").getError());
        assertEquals(UpdateProfileUseCase.Error.INVALID_EMAIL,
                useCase.execute(Fakes.OFFICER, UID, "0901234567", "không-phải-email", "x", "Lý do").getError());
        String longAddress = new String(new char[201]).replace('\0', 'a');
        assertEquals(UpdateProfileUseCase.Error.INVALID_ADDRESS,
                useCase.execute(Fakes.OFFICER, UID, "0901234567", "ok@email.com", longAddress, "Lý do").getError());
        assertEquals(UpdateProfileUseCase.Error.DUPLICATE_PHONE,
                useCase.execute(Fakes.OFFICER, UID, "0922222222", "ok@email.com", "x", "Lý do").getError());
        assertEquals(UpdateProfileUseCase.Error.NO_CHANGE, useCase.execute(Fakes.OFFICER, UID, "0901234567",
                "anh.pham@email.com", "Quận 7, TP.HCM", "Lý do").getError());
        assertEquals(UpdateProfileUseCase.Error.NOT_FOUND,
                useCase.execute(Fakes.OFFICER, "ai-do", "0901234567", "a@b.co", "x", "Lý do").getError());
        assertTrue(audit.logs.isEmpty());
        assertEquals("0901234567", repo.findByUid(UID).getPhone());
    }
}
