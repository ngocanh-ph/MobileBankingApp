package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountLookup;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.Bank;
import com.example.mobilebanking.domain.model.account.Beneficiary;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.account.SavingTerms;
import com.example.mobilebanking.domain.model.branch.Branch;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.InstallmentStatus;
import com.example.mobilebanking.domain.model.loan.LoanStatus;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.FeeTable;
import com.google.firebase.Timestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chuyển đổi hai chiều giữa model domain và document Firestore theo "MAV Bank Security and Data Model" (B1 đến B7).
 * Thuần Java (chỉ dùng kiểu Timestamp của Firebase) nên dễ kiểm thử độc lập. Tiền là long; ngày (LocalDate) lưu
 * chuỗi yyyy-MM-dd; thời điểm (Instant) lưu Timestamp. Document hỏng (thiếu trường, sai kiểu) trả null để lớp gọi bỏ qua.
 */
public final class FirestoreMappers {

    public static final String USERS = "users";
    public static final String KYC = "kyc";
    public static final String ACCOUNTS = "accounts";
    public static final String ACCOUNT_DIRECTORY = "accountDirectory";
    public static final String INSTALLMENTS = "installments";
    public static final String BENEFICIARIES = "beneficiaries";
    public static final String NOTIFICATIONS = "notifications";
    public static final String INTEREST_RATES = "interestRates";
    public static final String POLICY = "policy";
    public static final String POLICY_DOC = "main";
    public static final String BANKS = "banks";
    public static final String BRANCHES = "branches";
    public static final String AUDIT_LOGS = "auditLogs";

    /** Hành động chỉ cán bộ thực hiện; còn lại là của chính khách (đổi mật khẩu, hạn mức, PIN, thiết bị). */
    private static final Set<AuditAction> OFFICER_ACTIONS = EnumSet.of(AuditAction.CREATE_CUSTOMER,
            AuditAction.ENROLL_KYC, AuditAction.CREATE_ACCOUNT, AuditAction.CREATE_LOAN, AuditAction.DEPOSIT,
            AuditAction.UPDATE_INTEREST_RATE, AuditAction.EDIT_CUSTOMER, AuditAction.UNLOCK_CUSTOMER,
            AuditAction.RE_ENROLL_FACE, AuditAction.FACE_ENROLLMENT_PERMISSION, AuditAction.OFFICER_SELF_EDIT,
            AuditAction.LOCK_ACCOUNT, AuditAction.UNLOCK_ACCOUNT, AuditAction.CLOSE_ACCOUNT,
            AuditAction.ENROLL_FACE_AT_COUNTER);
    // TRANSFER và TRANSACTION do cả khách lẫn cán bộ ghi: vai trò thật do sổ cái điền (FirestoreTransferLedger).

    private FirestoreMappers() {
    }

    // ---- Kiểu cơ bản ----

    @NonNull
    public static Timestamp timestamp(@NonNull Instant instant) {
        return new Timestamp(Date.from(instant));
    }

    @Nullable
    public static Instant instant(@Nullable Object value) {
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toDate().toInstant();
        }
        if (value instanceof Date) {
            return ((Date) value).toInstant();
        }
        return null;
    }

    @Nullable
    static LocalDate date(@Nullable Object value) {
        if (value instanceof String && !((String) value).isEmpty()) {
            try {
                return LocalDate.parse((String) value);
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    @NonNull
    static String str(@NonNull Map<String, Object> data, @NonNull String key) {
        Object value = data.get(key);
        return value instanceof String ? (String) value : "";
    }

    static long num(@NonNull Map<String, Object> data, @NonNull String key, long fallback) {
        Object value = data.get(key);
        return value instanceof Number ? ((Number) value).longValue() : fallback;
    }

    static double dec(@NonNull Map<String, Object> data, @NonNull String key, double fallback) {
        Object value = data.get(key);
        return value instanceof Number ? ((Number) value).doubleValue() : fallback;
    }

    static boolean flag(@NonNull Map<String, Object> data, @NonNull String key) {
        return Boolean.TRUE.equals(data.get(key));
    }

    @Nullable
    private static <E extends Enum<E>> E enumOf(@NonNull Class<E> type, @Nullable Object value) {
        if (value instanceof String) {
            try {
                return Enum.valueOf(type, (String) value);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return null;
    }

    // ---- users (B1) ----

    /** Vai trò của document users, null nếu thiếu hoặc lạ. */
    @Nullable
    public static Role role(@NonNull Map<String, Object> data) {
        return enumOf(Role.class, data.get("role"));
    }

    /** Khách hàng từ users/{uid}; null nếu không phải CUSTOMER hoặc thiếu trường bắt buộc. */
    @Nullable
    public static Customer customer(@NonNull String uid, @NonNull Map<String, Object> data) {
        if (role(data) != Role.CUSTOMER) {
            return null;
        }
        CustomerStatus status = enumOf(CustomerStatus.class, data.get("status"));
        KycStatus kyc = enumOf(KycStatus.class, data.get("kycStatus"));
        LocalDate dob = date(data.get("dateOfBirth"));
        Instant createdAt = instant(data.get("createdAt"));
        if (status == null || kyc == null || dob == null || createdAt == null) {
            return null;
        }
        return new Customer(uid, str(data, "cif"), str(data, "fullName"), str(data, "nationalId"),
                str(data, "phone"), dob, str(data, "address"), str(data, "email"), status, kyc, createdAt,
                str(data, "createdBy"));
    }

    /** Người dùng đăng nhập (khách hoặc cán bộ) từ users/{uid}; null nếu thiếu vai trò. */
    @Nullable
    public static User user(@NonNull String uid, @NonNull Map<String, Object> data) {
        Role role = role(data);
        if (role == null) {
            return null;
        }
        String phone = str(data, "phone");
        String cif = str(data, "cif");
        String employeeCode = str(data, "employeeCode");
        String branch = str(data, "branch");
        String branchId = str(data, "branchId");
        return new User(uid, str(data, "fullName"), phone.isEmpty() ? null : phone, role, cif.isEmpty() ? null : cif,
                employeeCode.isEmpty() ? null : employeeCode, branch.isEmpty() ? null : branch,
                branchId.isEmpty() ? null : branchId);
    }

    /** users/{uid} của khách. {@code mustChangePassword} true với mật khẩu tạm do cán bộ cấp. */
    @NonNull
    public static Map<String, Object> customerDoc(@NonNull Customer customer, boolean mustChangePassword) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("role", Role.CUSTOMER.name());
        data.put("cif", customer.getCif());
        data.put("fullName", customer.getFullName());
        data.put("email", customer.getEmail());
        data.put("phone", customer.getPhone());
        data.put("nationalId", customer.getNationalId());
        data.put("dateOfBirth", customer.getDateOfBirth().toString());
        data.put("address", customer.getAddress());
        data.put("status", customer.getStatus().name());
        data.put("kycStatus", customer.getKycStatus().name());
        data.put("mustChangePassword", mustChangePassword);
        data.put("failedAuthCount", 0L);
        data.put("lockedUntil", null);
        data.put("createdAt", timestamp(customer.getCreatedAt()));
        data.put("createdBy", customer.getCreatedBy());
        return data;
    }

    /** users/{uid} của cán bộ (bootstrap bằng seed hoặc console). */
    @NonNull
    public static Map<String, Object> officerDoc(@NonNull String fullName, @NonNull String loginId,
                                                 @NonNull Instant createdAt) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("role", Role.OFFICER.name());
        data.put("fullName", fullName);
        data.put("email", LoginEmail.fromLoginId(loginId));
        data.put("phone", "");
        data.put("status", CustomerStatus.ACTIVE.name());
        data.put("mustChangePassword", false);
        data.put("createdAt", timestamp(createdAt));
        data.put("createdBy", "bootstrap");
        return data;
    }

    /** kyc/{uid}: bản ghi giữ chỗ cho eKYC thật (ảnh, vector) ở khối sau. */
    @NonNull
    public static Map<String, Object> kycStubDoc(@NonNull String enrolledBy, @NonNull Instant enrolledAt) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("modelVersion", "pending");
        data.put("enrolledBy", enrolledBy);
        data.put("enrolledAt", timestamp(enrolledAt));
        return data;
    }

    /** kyc/{uid} đầy đủ: vector (mảng số), ảnh mặt JPEG Base64 (có thể vắng), modelVersion, người và lúc đăng ký. */
    @NonNull
    public static Map<String, Object> kycDoc(@NonNull KycRecord record) {
        Map<String, Object> data = new LinkedHashMap<>();
        float[] embedding = record.getEmbedding();
        if (embedding != null) {
            List<Double> values = new ArrayList<>(embedding.length);
            for (float v : embedding) {
                values.add((double) v);
            }
            data.put("embedding", values);
        }
        if (record.getFaceJpegBase64() != null) {
            data.put("faceJpegBase64", record.getFaceJpegBase64());
        }
        if (record.getIdFrontBase64() != null) {
            data.put("idFrontBase64", record.getIdFrontBase64());
        }
        if (record.getIdBackBase64() != null) {
            data.put("idBackBase64", record.getIdBackBase64());
        }
        data.put("modelVersion", record.getModelVersion());
        data.put("enrolledBy", record.getEnrolledBy());
        data.put("enrolledAt", timestamp(record.getEnrolledAt()));
        data.put("enrollOpen", record.isEnrollmentOpen());
        return data;
    }

    /** Đọc kyc/{uid}; bản ghi giữ chỗ (không có embedding) vẫn trả về nhưng {@link KycRecord#hasEmbedding()} là false. */
    @Nullable
    public static KycRecord kyc(@NonNull String uid, @NonNull Map<String, Object> data) {
        Instant enrolledAt = instant(data.get("enrolledAt"));
        if (enrolledAt == null) {
            return null;
        }
        float[] embedding = null;
        Object raw = data.get("embedding");
        if (raw instanceof List && !((List<?>) raw).isEmpty()) {
            List<?> list = (List<?>) raw;
            embedding = new float[list.size()];
            for (int i = 0; i < embedding.length; i++) {
                Object item = list.get(i);
                if (!(item instanceof Number)) {
                    embedding = null;
                    break;
                }
                embedding[i] = ((Number) item).floatValue();
            }
        }
        String jpeg = str(data, "faceJpegBase64");
        String idFront = str(data, "idFrontBase64");
        String idBack = str(data, "idBackBase64");
        return new KycRecord(uid, embedding, jpeg.isEmpty() ? null : jpeg, str(data, "modelVersion"),
                str(data, "enrolledBy"), enrolledAt, idFront.isEmpty() ? null : idFront,
                idBack.isEmpty() ? null : idBack, Boolean.TRUE.equals(data.get("enrollOpen")));
    }

    // ---- accounts (B3) ----

    /**
     * Số dư trong domain: CHECKING là balance, SAVING là principal (còn gửi), MORTGAGE là outstanding (dư nợ gốc),
     * đúng tên trường của Data Model B3.
     */
    @NonNull
    public static Map<String, Object> accountDoc(@NonNull Account account, @NonNull Instant openedAt) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ownerUid", account.getOwnerUid());
        data.put("type", account.getType().name());
        data.put("status", account.getStatus().name());
        data.put("name", account.getName());
        data.put("openedAt", timestamp(openedAt));
        if (account.getOpenedBranchId() != null) {
            data.put("openedBranchId", account.getOpenedBranchId());
        }
        data.put("dailyUsed", account.getDailyUsed());
        data.put("dailyDate", account.getDailyDate() == null ? null : account.getDailyDate().toString());
        data.put("perTxnLimit", account.getPerTxnLimit());
        data.put("dailyLimit", account.getDailyLimit());
        switch (account.getType()) {
            case CHECKING:
                data.put("balance", account.getBalance());
                break;
            case SAVING:
                SavingTerms saving = account.getSavingTerms();
                data.put("principal", account.getBalance());
                // Ghi đúng giá trị đã lưu, không phải gốc đang tính: Rules không cho đổi trường này khi nạp, rút hay tất toán
                data.put("originalPrincipal", saving == null ? account.getBalance() : saving.getOriginalPrincipal());
                data.put("termMonths", account.getTermMonths());
                data.put("annualRate", account.getAnnualRatePercent());
                data.put("startDate", account.getSavingStartDate() == null ? null
                        : account.getSavingStartDate().toString());
                data.put("maturityDate", account.getMaturityDate() == null ? null
                        : account.getMaturityDate().toString());
                data.put("payoutAccount", saving == null ? null : saving.getPayoutAccount());
                data.put("settled", account.isSettled());
                break;
            default:
                LoanTerms terms = account.getLoanTerms();
                data.put("outstanding", account.getBalance());
                data.put("principal", terms == null ? account.getBalance() : terms.getPrincipal());
                data.put("annualRate", account.getAnnualRatePercent());
                data.put("termYears", terms == null ? null : terms.getTermYears());
                data.put("repaymentMethod", terms == null ? null : terms.getMethod().name());
                data.put("frequency", terms == null ? null : terms.getFrequency().name());
                data.put("startDate", terms == null ? null : terms.getStartDate().toString());
                data.put("nextDueDate", account.getNextDueDate() == null ? null : account.getNextDueDate().toString());
                data.put("nextDueAmount", account.getNextDueAmount());
                data.put("repayAccount", account.getRepayAccount());
                data.put("loanStatus", account.getLoanStatus() == null ? null : account.getLoanStatus().name());
                break;
        }
        return data;
    }

    /** accountDirectory/{số tài khoản}: chỉ tên chủ, loại, trạng thái, mã ngân hàng (B3b). */
    @NonNull
    public static Map<String, Object> directoryDoc(@NonNull String ownerName, @NonNull AccountType type,
                                                   @NonNull AccountStatus status, @NonNull String bankCode) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ownerName", ownerName);
        data.put("type", type.name());
        data.put("status", status.name());
        data.put("bankCode", bankCode);
        return data;
    }

    @Nullable
    public static AccountLookup lookup(@NonNull String accountNumber, @NonNull Map<String, Object> data) {
        AccountType type = enumOf(AccountType.class, data.get("type"));
        AccountStatus status = enumOf(AccountStatus.class, data.get("status"));
        String bankCode = str(data, "bankCode");
        String ownerName = str(data, "ownerName");
        if (type != AccountType.CHECKING || status != AccountStatus.ACTIVE || bankCode.isEmpty()
                || ownerName.isEmpty()) {
            return null;
        }
        return new AccountLookup(bankCode, accountNumber, ownerName);
    }

    /** Tài khoản từ accounts/{số}; null nếu số không hợp lệ hoặc thiếu trường theo loại. */
    @Nullable
    public static Account account(@NonNull String number, @NonNull Map<String, Object> data) {
        try {
            return buildAccount(number, data);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Nullable
    private static Account buildAccount(String number, Map<String, Object> data) {
        Account account = buildAccountCore(number, data);
        return account == null ? null
                : account.withOpening(instant(data.get("openedAt")), strOrNull(data, "openedBranchId"));
    }

    @Nullable
    private static Account buildAccountCore(String number, Map<String, Object> data) {
        AccountType type = enumOf(AccountType.class, data.get("type"));
        AccountStatus status = enumOf(AccountStatus.class, data.get("status"));
        String owner = str(data, "ownerUid");
        if (type == null || status == null || owner.isEmpty()) {
            return null;
        }
        String name = str(data, "name");
        long perTxn = num(data, "perTxnLimit", Account.DEFAULT_PER_TXN_LIMIT);
        long daily = num(data, "dailyLimit", Account.DEFAULT_DAILY_LIMIT);
        switch (type) {
            case CHECKING:
                return Account.checking(number, owner, name, num(data, "balance", 0), status, perTxn, daily,
                        num(data, "dailyUsed", 0), date(data.get("dailyDate")));
            case SAVING: {
                LocalDate maturity = date(data.get("maturityDate"));
                LocalDate start = date(data.get("startDate"));
                if (maturity == null || start == null || !(data.get("termMonths") instanceof Number)) {
                    return null;
                }
                SavingTerms terms = new SavingTerms(start, strOrNull(data, "payoutAccount"),
                        num(data, "originalPrincipal", num(data, "principal", 0)), flag(data, "settled"));
                Account saving = Account.saving(number, owner, name, num(data, "principal", 0),
                        dec(data, "annualRate", 0), (int) num(data, "termMonths", 0), maturity, terms);
                if (terms.isSettled()) {
                    saving = saving.asSettledSaving();
                }
                return saving.withLimits(perTxn, daily);
            }
            default: {
                LocalDate start = date(data.get("startDate"));
                RepaymentMethod method = enumOf(RepaymentMethod.class, data.get("repaymentMethod"));
                RepaymentFrequency frequency = enumOf(RepaymentFrequency.class, data.get("frequency"));
                LoanStatus loanStatus = enumOf(LoanStatus.class, data.get("loanStatus"));
                String repay = strOrNull(data, "repayAccount");
                if (start == null || method == null || frequency == null || loanStatus == null || repay == null) {
                    return null;
                }
                LoanTerms terms = new LoanTerms(num(data, "principal", 0), dec(data, "annualRate", 0),
                        (int) num(data, "termYears", 0), method, frequency, start);
                LocalDate nextDue = date(data.get("nextDueDate"));
                Long nextAmount = data.get("nextDueAmount") instanceof Number
                        ? Long.valueOf(((Number) data.get("nextDueAmount")).longValue()) : null;
                Account loan = Account.mortgage(number, owner, name, terms, repay, nextDue == null ? start : nextDue,
                        nextAmount == null ? 0 : nextAmount);
                return loan.withLoanProgress(num(data, "outstanding", 0), nextDue, nextAmount, loanStatus)
                        .withLimits(perTxn, daily);
            }
        }
    }

    @Nullable
    private static String strOrNull(Map<String, Object> data, String key) {
        Object value = data.get(key);
        return value instanceof String && !((String) value).isEmpty() ? (String) value : null;
    }

    // ---- installments (accounts/{n}/installments/{no}) ----

    @NonNull
    public static Map<String, Object> installmentDoc(@NonNull Installment installment) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("no", installment.getNo());
        data.put("dueDate", installment.getDueDate().toString());
        data.put("principalPart", installment.getPrincipalPart());
        data.put("interestPart", installment.getInterestPart());
        data.put("total", installment.getTotal());
        data.put("balanceAfter", installment.getBalanceAfter());
        data.put("status", installment.getStatus().name());
        data.put("paidTxnId", null);
        return data;
    }

    @Nullable
    public static Installment installment(@NonNull Map<String, Object> data) {
        LocalDate due = date(data.get("dueDate"));
        InstallmentStatus status = enumOf(InstallmentStatus.class, data.get("status"));
        if (due == null || status == null || !(data.get("no") instanceof Number)) {
            return null;
        }
        return new Installment((int) num(data, "no", 0), due, num(data, "principalPart", 0),
                num(data, "interestPart", 0), num(data, "balanceAfter", 0), status);
    }

    // ---- notifications, beneficiaries (subcollection của users) ----

    @NonNull
    public static Map<String, Object> notificationDoc(@NonNull Notification notification) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", notification.getType().name());
        data.put("title", notification.getTitle());
        data.put("body", notification.getBody());
        data.put("deepLink", notification.getDeepLink());
        data.put("read", notification.isRead());
        data.put("createdAt", timestamp(notification.getCreatedAt()));
        return data;
    }

    @Nullable
    public static Notification notification(@NonNull String id, @NonNull Map<String, Object> data) {
        Notification.Type type = enumOf(Notification.Type.class, data.get("type"));
        Instant createdAt = instant(data.get("createdAt"));
        if (type == null || createdAt == null) {
            return null;
        }
        return new Notification(id, type, str(data, "title"), str(data, "body"), createdAt, flag(data, "read"),
                strOrNull(data, "deepLink"));
    }

    @NonNull
    public static Map<String, Object> beneficiaryDoc(@NonNull String bankCode, @NonNull String accountNumber,
                                                     @NonNull String name, @NonNull String alias,
                                                     @NonNull Instant createdAt) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bankCode", bankCode);
        data.put("accountNumber", accountNumber);
        data.put("name", name);
        data.put("alias", alias);
        data.put("createdAt", timestamp(createdAt));
        return data;
    }

    @Nullable
    public static Beneficiary beneficiary(@NonNull String id, @NonNull Map<String, Object> data) {
        Instant createdAt = instant(data.get("createdAt"));
        String bankCode = str(data, "bankCode");
        String number = str(data, "accountNumber");
        if (createdAt == null || bankCode.isEmpty() || number.isEmpty()) {
            return null;
        }
        return new Beneficiary(id, bankCode, number, str(data, "name"), createdAt, str(data, "alias"));
    }

    // ---- interestRates, policy, banks, branches ----

    @NonNull
    public static Map<String, Object> interestRateDoc(@NonNull InterestRate rate) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("termMonths", rate.getTermMonths());
        data.put("annualRate", rate.getAnnualRatePercent());
        data.put("updatedBy", rate.getUpdatedBy());
        data.put("updatedAt", timestamp(rate.getUpdatedAt()));
        return data;
    }

    @Nullable
    public static InterestRate interestRate(@NonNull Map<String, Object> data) {
        Instant updatedAt = instant(data.get("updatedAt"));
        if (!(data.get("termMonths") instanceof Number) || !(data.get("annualRate") instanceof Number)
                || updatedAt == null) {
            return null;
        }
        return new InterestRate((int) num(data, "termMonths", 0), dec(data, "annualRate", 0),
                str(data, "updatedBy"), updatedAt);
    }

    @NonNull
    public static Map<String, Object> policyDoc(@NonNull Policy policy) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("biometricPerTxn", policy.getBiometricPerTxn());
        data.put("biometricDaily", policy.getBiometricDaily());
        data.put("defaultPerTxnLimit", policy.getDefaultPerTxnLimit());
        data.put("defaultDailyLimit", policy.getDefaultDailyLimit());
        data.put("interbankMaxPerTxn", policy.getInterbankMaxPerTxn());
        Map<String, Object> fees = new LinkedHashMap<>();
        fees.put("internalFee", policy.getFeeTable().getInternalFee());
        List<Map<String, Object>> tiers = new ArrayList<>();
        for (FeeTable.Tier tier : policy.getFeeTable().getExternalTiers()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("minAmount", tier.getMinAmount());
            item.put("fee", tier.getFee());
            tiers.add(item);
        }
        fees.put("externalTiers", tiers);
        data.put("feeTable", fees);
        data.put("otpMaxAttempts", policy.getOtpMaxAttempts());
        data.put("lockMinutes", policy.getLockMinutes());
        data.put("demandRate", policy.getDemandRatePercent());
        data.put("faceMatchThreshold", policy.getFaceMatchThreshold());
        return data;
    }

    /** Policy từ policy/main; thiếu trường nào thì lấy giá trị mô phỏng mặc định của trường đó. */
    @NonNull
    public static Policy policy(@NonNull Map<String, Object> data) {
        Policy fallback = Policy.simulatedDefault();
        FeeTable feeTable = fallback.getFeeTable();
        Object fees = data.get("feeTable");
        if (fees instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> feeMap = (Map<String, Object>) fees;
            List<FeeTable.Tier> tiers = new ArrayList<>();
            Object rawTiers = feeMap.get("externalTiers");
            if (rawTiers instanceof List) {
                for (Object raw : (List<?>) rawTiers) {
                    if (raw instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> tier = (Map<String, Object>) raw;
                        tiers.add(new FeeTable.Tier(num(tier, "minAmount", 0), num(tier, "fee", 0)));
                    }
                }
            }
            try {
                feeTable = new FeeTable(num(feeMap, "internalFee", feeTable.getInternalFee()),
                        tiers.isEmpty() ? feeTable.getExternalTiers() : tiers);
            } catch (IllegalArgumentException e) {
                feeTable = fallback.getFeeTable();
            }
        }
        return new Policy(num(data, "biometricPerTxn", fallback.getBiometricPerTxn()),
                num(data, "biometricDaily", fallback.getBiometricDaily()),
                num(data, "defaultPerTxnLimit", fallback.getDefaultPerTxnLimit()),
                num(data, "defaultDailyLimit", fallback.getDefaultDailyLimit()),
                num(data, "interbankMaxPerTxn", fallback.getInterbankMaxPerTxn()), feeTable,
                (int) num(data, "otpMaxAttempts", fallback.getOtpMaxAttempts()),
                (int) num(data, "lockMinutes", fallback.getLockMinutes()),
                dec(data, "demandRate", fallback.getDemandRatePercent()),
                dec(data, "faceMatchThreshold", fallback.getFaceMatchThreshold()));
    }

    @NonNull
    public static Map<String, Object> bankDoc(@NonNull Bank bank) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", bank.getName());
        data.put("fullName", bank.getFullName());
        data.put("shortName", bank.getCode());
        data.put("active", bank.isActive());
        return data;
    }

    @Nullable
    public static Bank bank(@NonNull String code, @NonNull Map<String, Object> data) {
        String name = str(data, "name");
        return name.isEmpty() ? null : new Bank(code, name, str(data, "fullName"), flag(data, "active"));
    }

    @NonNull
    public static Map<String, Object> branchDoc(@NonNull Branch branch) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", branch.getName());
        data.put("address", branch.getAddress());
        data.put("latitude", branch.getLatitude());
        data.put("longitude", branch.getLongitude());
        data.put("openHours", branch.getOpenHours());
        data.put("phone", branch.getPhone());
        data.put("type", branch.getType().name());
        return data;
    }

    @Nullable
    public static Branch branch(@NonNull String id, @NonNull Map<String, Object> data) {
        Branch.Type type = enumOf(Branch.Type.class, data.get("type"));
        if (type == null || !(data.get("latitude") instanceof Number) || !(data.get("longitude") instanceof Number)) {
            return null;
        }
        try {
            return new Branch(id, type, str(data, "name"), str(data, "address"), dec(data, "latitude", 0),
                    dec(data, "longitude", 0), str(data, "openHours"), str(data, "phone"));
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---- auditLogs (B7) ----

    @NonNull
    public static Map<String, Object> auditDoc(@NonNull AuditLog log, @NonNull String deviceId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("actorUid", log.getActorUid());
        data.put("actorRole", (isOfficerActor(log) ? Role.OFFICER : Role.CUSTOMER).name());
        data.put("action", log.getAction().name());
        data.put("targetType", targetType(log.getAction()));
        data.put("targetId", log.getTargetId());
        data.put("before", new LinkedHashMap<>(log.getBefore()));
        data.put("after", new LinkedHashMap<>(log.getAfter()));
        data.put("deviceId", deviceId);
        data.put("at", timestamp(log.getAt()));
        return data;
    }

    /**
     * Vai trò người ghi log, phải khớp {@code isOfficer()} trong Security Rules. LOCK_CUSTOMER do cả hai bên ghi: khách bị
     * khóa tự động vì nhập sai PIN (người ghi chính là đối tượng, SmartOtpManager) hoặc cán bộ khóa theo yêu cầu (người ghi
     * khác đối tượng), nên phân biệt bằng việc người ghi có phải đối tượng hay không.
     */
    private static boolean isOfficerActor(@NonNull AuditLog log) {
        if (log.getAction() == AuditAction.LOCK_CUSTOMER) {
            return !log.getActorUid().equals(log.getTargetId());
        }
        return OFFICER_ACTIONS.contains(log.getAction());
    }

    @NonNull
    private static String targetType(@NonNull AuditAction action) {
        switch (action) {
            case CREATE_ACCOUNT:
            case CREATE_LOAN:
            case DEPOSIT:
            case UPDATE_LIMITS:
                return "ACCOUNT";
            case TRANSFER:
            case TRANSACTION:
                return "TRANSACTION";
            case UPDATE_INTEREST_RATE:
                return "INTEREST_RATE";
            case REMOVE_DEVICE:
            case TRUST_DEVICE:
                return "DEVICE";
            default:
                return "USER";
        }
    }

    @Nullable
    public static AuditLog audit(@NonNull String id, @NonNull Map<String, Object> data) {
        AuditAction action = enumOf(AuditAction.class, data.get("action"));
        Instant at = instant(data.get("at"));
        if (action == null || at == null) {
            return null;
        }
        return new AuditLog(id, str(data, "actorUid"), action, str(data, "targetId"), stringMap(data.get("before")),
                stringMap(data.get("after")), at);
    }

    @NonNull
    private static Map<String, String> stringMap(@Nullable Object raw) {
        if (!(raw instanceof Map)) {
            return Collections.emptyMap();
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
            result.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
        }
        return result;
    }
}
