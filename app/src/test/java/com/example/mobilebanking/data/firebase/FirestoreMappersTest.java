package com.example.mobilebanking.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.Beneficiary;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.account.SavingTerms;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.LoanStatus;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.service.loan.LoanSchedulers;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FirestoreMappersTest {

    private static final Instant NOW = Instant.parse("2026-10-20T03:00:00Z");

    private static Customer customer() {
        return new Customer("uid-1", "0012345", "Phạm Ngọc Anh", "079201001234", "0901234567",
                LocalDate.of(2005, 11, 25), "12 Nguyễn Văn Linh", "anh@email.com", CustomerStatus.ACTIVE,
                KycStatus.ENROLLED, NOW, "off-1");
    }

    @Test
    public void customerRoundTrips() {
        Map<String, Object> doc = FirestoreMappers.customerDoc(customer(), true);
        assertEquals("CUSTOMER", doc.get("role"));
        assertEquals(Boolean.TRUE, doc.get("mustChangePassword"));
        Customer back = FirestoreMappers.customer("uid-1", doc);
        assertNotNull(back);
        assertEquals("0012345", back.getCif());
        assertEquals("0901234567", back.getPhone());
        assertEquals(LocalDate.of(2005, 11, 25), back.getDateOfBirth());
        assertEquals(NOW, back.getCreatedAt());
        assertTrue(back.isEligibleForAccounts());
    }

    @Test
    public void officerDocIsNotACustomerButIsAUser() {
        Map<String, Object> doc = FirestoreMappers.officerDoc("Trần Minh Quân", "officer01", NOW);
        assertNull(FirestoreMappers.customer("off-1", doc));
        User user = FirestoreMappers.user("off-1", doc);
        assertNotNull(user);
        assertEquals(Role.OFFICER, user.getRole());
        assertNull(user.getPhone());
        assertEquals("officer01@mavbank.app", doc.get("email"));
    }

    @Test
    public void damagedCustomerDocsAreSkipped() {
        Map<String, Object> noDob = FirestoreMappers.customerDoc(customer(), false);
        noDob.remove("dateOfBirth");
        assertNull(FirestoreMappers.customer("uid-1", noDob));
        Map<String, Object> badStatus = FirestoreMappers.customerDoc(customer(), false);
        badStatus.put("status", "BANNED");
        assertNull(FirestoreMappers.customer("uid-1", badStatus));
    }

    @Test
    public void checkingAccountRoundTripsWithLimitsAndDailyUsage() {
        Account account = Account.checking("3344345334", "uid-1", "Thanh toán chính", 4_055_000L,
                AccountStatus.ACTIVE, 50_000_000L, 100_000_000L, 2_000_000L, LocalDate.of(2026, 10, 20));
        Map<String, Object> doc = FirestoreMappers.accountDoc(account, NOW);
        assertEquals(4_055_000L, doc.get("balance"));
        Account back = FirestoreMappers.account("3344345334", doc);
        assertNotNull(back);
        assertEquals(AccountType.CHECKING, back.getType());
        assertEquals(4_055_000L, back.getBalance());
        assertEquals(50_000_000L, back.getPerTxnLimit());
        assertEquals(100_000_000L, back.getDailyLimit());
        assertEquals(2_000_000L, back.getDailyUsed());
        assertEquals(LocalDate.of(2026, 10, 20), back.getDailyDate());
    }

    @Test
    public void savingAccountUsesDataModelFieldNames() {
        LocalDate maturity = LocalDate.of(2027, 4, 20);
        Account saving = Account.saving("5566001122", "uid-1", "Tiết kiệm 6 tháng", 50_000_000L, 5.2, 6, maturity,
                new SavingTerms(LocalDate.of(2026, 10, 20), "3344345334", 50_000_000L, false));
        Map<String, Object> doc = FirestoreMappers.accountDoc(saving, NOW);
        assertEquals(50_000_000L, doc.get("principal"));
        assertEquals(5.2, (Double) doc.get("annualRate"), 0.0);
        assertEquals("3344345334", doc.get("payoutAccount"));
        assertEquals(Boolean.FALSE, doc.get("settled"));
        Account back = FirestoreMappers.account("5566001122", doc);
        assertNotNull(back);
        assertEquals(AccountType.SAVING, back.getType());
        assertEquals(50_000_000L, back.getBalance());
        assertEquals(Integer.valueOf(6), back.getTermMonths());
        assertEquals(maturity, back.getMaturityDate());
        assertEquals("3344345334", back.getSavingTerms().getPayoutAccount());
        assertFalse(back.isSettled());
    }

    @Test
    public void settledSavingStaysClosedWithZeroBalance() {
        Account saving = Account.saving("5566001122", "uid-1", "Tiết kiệm", 50_000_000L, 5.2, 6,
                LocalDate.of(2026, 10, 20),
                new SavingTerms(LocalDate.of(2026, 4, 20), "3344345334", 50_000_000L, false)).asSettledSaving();
        Account back = FirestoreMappers.account("5566001122", FirestoreMappers.accountDoc(saving, NOW));
        assertNotNull(back);
        assertTrue(back.isSettled());
        assertEquals(0L, back.getBalance());
        assertEquals(AccountStatus.CLOSED, back.getStatus());
        assertEquals(50_000_000L, back.getSavingPrincipal());
    }

    @Test
    public void mortgageAccountRoundTripsOutstandingAndStatus() {
        LoanTerms terms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, LocalDate.of(2026, 9, 20));
        List<Installment> schedule = LoanSchedulers.generate(terms);
        Account loan = Account.mortgage("9900112233", "uid-1", "Vay thế chấp", terms, "3344345334",
                schedule.get(0).getDueDate(), schedule.get(0).getTotal())
                .withLoanProgress(840_000_000L, schedule.get(1).getDueDate(), schedule.get(1).getTotal(),
                        LoanStatus.OVERDUE);
        Map<String, Object> doc = FirestoreMappers.accountDoc(loan, NOW);
        assertEquals(840_000_000L, doc.get("outstanding"));
        assertEquals(850_000_000L, doc.get("principal"));
        assertEquals("REDUCING_BALANCE", doc.get("repaymentMethod"));
        Account back = FirestoreMappers.account("9900112233", doc);
        assertNotNull(back);
        assertEquals(840_000_000L, back.getBalance());
        assertEquals(LoanStatus.OVERDUE, back.getLoanStatus());
        assertEquals(schedule.get(1).getDueDate(), back.getNextDueDate());
        assertEquals("3344345334", back.getRepayAccount());
        assertEquals(850_000_000L, back.getLoanTerms().getPrincipal());
    }

    @Test
    public void accountWithInvalidNumberOrMissingFieldsIsSkipped() {
        Account ok = Account.checking("3344345334", "uid-1", "A", 1L);
        Map<String, Object> doc = FirestoreMappers.accountDoc(ok, NOW);
        assertNull(FirestoreMappers.account("123", doc));
        doc.remove("ownerUid");
        assertNull(FirestoreMappers.account("3344345334", doc));
        Map<String, Object> savingWithoutDates = new HashMap<>();
        savingWithoutDates.put("ownerUid", "u");
        savingWithoutDates.put("type", "SAVING");
        savingWithoutDates.put("status", "ACTIVE");
        assertNull(FirestoreMappers.account("5566001122", savingWithoutDates));
    }

    @Test
    public void installmentRoundTrips() {
        LoanTerms terms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.ANNUITY, RepaymentFrequency.BIWEEKLY,
                LocalDate.of(2026, 9, 20));
        Installment first = LoanSchedulers.generate(terms).get(0);
        Map<String, Object> doc = FirestoreMappers.installmentDoc(first);
        assertEquals(first.getTotal(), doc.get("total"));
        Installment back = FirestoreMappers.installment(doc);
        assertNotNull(back);
        assertEquals(first.getNo(), back.getNo());
        assertEquals(first.getDueDate(), back.getDueDate());
        assertEquals(first.getTotal(), back.getTotal());
        assertEquals(first.getStatus(), back.getStatus());
    }

    @Test
    public void notificationBeneficiaryAndRateRoundTrip() {
        Notification notification = new Notification("n1", Notification.Type.TRANSFER_RECEIVED, "Nhận tiền",
                "Nội dung", NOW, false, "account/3344345334");
        Notification n = FirestoreMappers.notification("n1", FirestoreMappers.notificationDoc(notification));
        assertNotNull(n);
        assertEquals(Notification.Type.TRANSFER_RECEIVED, n.getType());
        assertFalse(n.isRead());
        assertEquals("account/3344345334", n.getDeepLink());

        Beneficiary b = FirestoreMappers.beneficiary("b1",
                FirestoreMappers.beneficiaryDoc("VCB", "998877665544", "Lê Thu Hà", "Chị Hà", NOW));
        assertNotNull(b);
        assertEquals("Chị Hà", b.getLabel());
        assertTrue(b.isSameAccount("VCB", "998877665544"));

        InterestRate rate = FirestoreMappers.interestRate(
                FirestoreMappers.interestRateDoc(new InterestRate(0, 0.5, "off-1", NOW)));
        assertNotNull(rate);
        assertEquals(0, rate.getTermMonths());
        assertEquals(0.5, rate.getAnnualRatePercent(), 0.0);
    }

    @Test
    public void policyRoundTripsIncludingFeeTiers() {
        Policy policy = Policy.simulatedDefault();
        Policy back = FirestoreMappers.policy(FirestoreMappers.policyDoc(policy));
        assertEquals(policy.getBiometricPerTxn(), back.getBiometricPerTxn());
        assertEquals(policy.getBiometricDaily(), back.getBiometricDaily());
        assertEquals(policy.getDemandRatePercent(), back.getDemandRatePercent(), 0.0);
        assertEquals(policy.getFeeTable().getExternalTiers().size(), back.getFeeTable().getExternalTiers().size());
        assertEquals(5_500L, back.getFeeTable().getExternalTiers().get(1).getFee());
    }

    @Test
    public void emptyPolicyDocFallsBackToSimulatedDefaults() {
        Policy back = FirestoreMappers.policy(Collections.<String, Object>emptyMap());
        assertEquals(10_000_000L, back.getBiometricPerTxn());
        assertEquals(20_000_000L, back.getBiometricDaily());
    }

    @Test
    public void lockCustomerAuditRoleDependsOnWhoWroteIt() {
        Map<String, String> none = Collections.<String, String>emptyMap();
        // Cán bộ khóa khách theo yêu cầu: người ghi khác đối tượng
        AuditLog byOfficer = new AuditLog("l1", "off-1", AuditAction.LOCK_CUSTOMER, "uid-1", none, none, NOW);
        assertEquals("OFFICER", FirestoreMappers.auditDoc(byOfficer, "d").get("actorRole"));
        // Khách tự bị khóa vì sai PIN quá nhiều: người ghi chính là đối tượng
        AuditLog byLockout = new AuditLog("l2", "uid-1", AuditAction.LOCK_CUSTOMER, "uid-1", none, none, NOW);
        assertEquals("CUSTOMER", FirestoreMappers.auditDoc(byLockout, "d").get("actorRole"));
    }

    @Test
    public void auditDocMarksActorRoleAndTarget() {
        Map<String, String> before = new LinkedHashMap<>();
        before.put("phone", "0901234567");
        Map<String, String> after = new LinkedHashMap<>();
        after.put("phone", "0909999999");
        after.put("reason", "Khách đổi số");
        AuditLog log = new AuditLog("a1", "off-1", AuditAction.EDIT_CUSTOMER, "uid-1", before, after, NOW);
        Map<String, Object> doc = FirestoreMappers.auditDoc(log, "device-1");
        assertEquals("OFFICER", doc.get("actorRole"));
        assertEquals("USER", doc.get("targetType"));
        assertEquals("device-1", doc.get("deviceId"));
        AuditLog back = FirestoreMappers.audit("a1", doc);
        assertNotNull(back);
        assertEquals(AuditAction.EDIT_CUSTOMER, back.getAction());
        assertEquals("Khách đổi số", back.getAfter().get("reason"));

        AuditLog own = new AuditLog("a2", "uid-1", AuditAction.CHANGE_PASSWORD, "uid-1",
                Collections.<String, String>emptyMap(), Collections.<String, String>emptyMap(), NOW);
        assertEquals("CUSTOMER", FirestoreMappers.auditDoc(own, "d").get("actorRole"));
        AuditLog limits = new AuditLog("a3", "uid-1", AuditAction.UPDATE_LIMITS, "3344345334",
                Collections.<String, String>emptyMap(), Collections.<String, String>emptyMap(), NOW);
        assertEquals("ACCOUNT", FirestoreMappers.auditDoc(limits, "d").get("targetType"));
    }

    @Test
    public void directoryLookupOnlyForActiveCheckingAccounts() {
        Map<String, Object> checking = FirestoreMappers.directoryDoc("PHAM NGOC ANH", AccountType.CHECKING,
                AccountStatus.ACTIVE, "MAV");
        assertEquals("PHAM NGOC ANH", FirestoreMappers.lookup("3344345334", checking).getOwnerName());
        Map<String, Object> saving = FirestoreMappers.directoryDoc("PHAM NGOC ANH", AccountType.SAVING,
                AccountStatus.ACTIVE, "MAV");
        assertNull(FirestoreMappers.lookup("5566001122", saving));
        Map<String, Object> frozen = FirestoreMappers.directoryDoc("PHAM NGOC ANH", AccountType.CHECKING,
                AccountStatus.FROZEN, "MAV");
        assertNull(FirestoreMappers.lookup("3344345334", frozen));
    }
}
