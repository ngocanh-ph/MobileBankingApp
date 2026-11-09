package com.example.mobilebanking.data.firebase;

import static org.junit.Assume.assumeTrue;

import androidx.annotation.NonNull;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.data.MockAccountDirectoryRepository;
import com.example.mobilebanking.data.MockAccountRepository;
import com.example.mobilebanking.data.MockBankRepository;
import com.example.mobilebanking.data.MockBankStore;
import com.example.mobilebanking.data.MockBranchRepository;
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
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.domain.service.face.FaceMath;
import com.example.mobilebanking.domain.service.loan.LoanSchedulers;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Xuất dữ liệu mẫu ra {@code firebase/seed/seed-data.json} cho script {@code firebase/seed/seed.mjs} nạp lên Firebase.
 * Dùng đúng các mapper của app ({@link FirestoreMappers}, {@link TransactionDocs}) và dữ liệu mock nên document có đúng
 * hình dạng app đọc. Chỉ chạy khi đặt biến môi trường {@code SEED_EXPORT=1} (npm run seed tự đặt); chạy test thường thì bỏ qua.
 * Ngày trong dữ liệu tính theo hôm nay lúc xuất nên mỗi lần nạp lại đều "mới".
 */
public class SeedDataExporter {

    public static final String PASSWORD = "Mav@12345";
    private static final String OFFICER_LOGIN = "officer01";
    private static final String ANH_PHONE = "0901234567";
    private static final String KHOA_PHONE = "0933221100";
    private static final String MAI_PHONE = "0912345678";

    /** uid cố định để script tạo user Auth đúng uid này, nạp lại nhiều lần không lệch. */
    private static final String OFFICER_UID = "officer-officer01";
    /** Chi nhánh mẫu cho officer và các tài khoản mở tại quầy. */
    private static final String SEED_BRANCH_ID = "br-q1";
    private static final String ANH_UID = "cus-" + ANH_PHONE;
    private static final String KHOA_UID = "cus-" + KHOA_PHONE;
    private static final String MAI_UID = "cus-" + MAI_PHONE;

    private static final String MODEL_VERSION = "tflite-112-128-nchw-x2";
    private static final int EMBEDDING_DIMENSION = 128;

    private final List<Object[]> docs = new ArrayList<>();
    private final List<String[]> authUsers = new ArrayList<>();

    @Test
    public void exportSeedData() throws IOException {
        assumeTrue("1".equals(System.getenv("SEED_EXPORT")));
        build();
        StringBuilder out = new StringBuilder("{\n  \"authUsers\": [\n");
        for (int i = 0; i < authUsers.size(); i++) {
            String[] u = authUsers.get(i);
            out.append("    {\"uid\": ").append(quote(u[0])).append(", \"email\": ").append(quote(u[1]))
                    .append(", \"password\": ").append(quote(u[2])).append(", \"loginId\": ").append(quote(u[3]))
                    .append('}').append(i + 1 < authUsers.size() ? "," : "").append('\n');
        }
        out.append("  ],\n  \"docs\": [\n");
        for (int i = 0; i < docs.size(); i++) {
            out.append("    {\"path\": ").append(quote((String) docs.get(i)[0])).append(", \"data\": ");
            json(docs.get(i)[1], out);
            out.append('}').append(i + 1 < docs.size() ? "," : "").append('\n');
        }
        out.append("  ]\n}\n");
        Path target = Paths.get("..", "firebase", "seed", "seed-data.json").toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Files.write(target, out.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("Đã xuất " + docs.size() + " document, " + authUsers.size() + " user Auth ra " + target);
    }

    private void build() {
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(DateUtils.VIETNAM);

        for (String loginId : new String[]{OFFICER_LOGIN, ANH_PHONE, KHOA_PHONE, MAI_PHONE}) {
            String uid = loginId.equals(OFFICER_LOGIN) ? OFFICER_UID : "cus-" + loginId;
            authUsers.add(new String[]{uid, LoginEmail.fromLoginId(loginId), PASSWORD, loginId});
        }

        Customer anh = new Customer(ANH_UID, "0012345", "Phạm Ngọc Anh", "079201001234", ANH_PHONE,
                LocalDate.of(2005, 11, 25), "12 Nguyễn Văn Linh, Q.7, TP.HCM", "anh.pham@email.com",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, at(LocalDate.of(2026, 9, 1), 9, 0), OFFICER_UID);
        Customer khoa = new Customer(KHOA_UID, "0012301", "Trần Minh Khoa", "079195004321", KHOA_PHONE,
                LocalDate.of(1995, 3, 14), "45 Lê Lợi, Q.1, TP.HCM", "", CustomerStatus.ACTIVE, KycStatus.ENROLLED,
                at(LocalDate.of(2026, 9, 5), 14, 30), OFFICER_UID);
        Customer mai = new Customer(MAI_UID, "0012346", "Đỗ Thị Mai", "079300112233", MAI_PHONE,
                LocalDate.of(2000, 1, 20), "8 Trần Hưng Đạo, Q.5, TP.HCM", "mai.do@email.com",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, at(today, 10, 15), OFFICER_UID);
        Map<String, Object> officer = FirestoreMappers.officerDoc("Trần Minh Quân", OFFICER_LOGIN, now);
        officer.put("branchId", SEED_BRANCH_ID);
        set(FirestoreMappers.USERS + "/" + OFFICER_UID, officer);
        // Mọi khách mẫu đều dùng "mật khẩu tạm" như khách mới của ngân hàng: lần đăng nhập đầu phải đổi mật khẩu rồi tạo PIN
        for (Customer customer : new Customer[]{anh, khoa}) {
            set(FirestoreMappers.USERS + "/" + customer.getUid(), FirestoreMappers.customerDoc(customer, true));
            set(FirestoreMappers.KYC + "/" + customer.getUid(), FirestoreMappers.kycDoc(syntheticKyc(
                    customer.getUid(), customer.getCif(), customer.getCreatedAt())));
        }
        // Mai: giống hai khách trên, thêm chưa có khuôn mặt (kyc giữ chỗ)
        set(FirestoreMappers.USERS + "/" + MAI_UID, FirestoreMappers.customerDoc(mai, true));
        set(FirestoreMappers.KYC + "/" + MAI_UID, FirestoreMappers.kycStubDoc(OFFICER_UID, mai.getCreatedAt()));

        String primary = MockAccountRepository.PRIMARY_ACCOUNT_NUMBER;
        LocalDate maturity = today.plusDays(6);
        LocalDate firstDue = today.plusDays(28);
        LoanTerms loanTerms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, firstDue.minusMonths(1));
        List<Installment> schedule = LoanSchedulers.generate(loanTerms);
        LoanTerms biweeklyTerms = MockBankStore.biweeklyLoanTerms(today);
        List<Installment> biweeklySchedule = LoanSchedulers.generate(biweeklyTerms);
        List<Account> accounts = new ArrayList<>();
        accounts.add(Account.checking(primary, ANH_UID, "Thanh toán chính", 4_055_000L, AccountStatus.ACTIVE,
                50_000_000L, 100_000_000L, 0L, null));
        accounts.add(Account.checking("7788120944", ANH_UID, "Thanh toán phụ", 1_200_000L));
        accounts.add(Account.checking(MockAccountRepository.THIRD_CHECKING_NUMBER, ANH_UID, "Thanh toán dự phòng",
                150_000_000L));
        accounts.add(Account.saving("5566001122", ANH_UID, "Tiết kiệm 6 tháng", 50_000_000L, 5.2, 6, maturity,
                new SavingTerms(maturity.minusMonths(6), primary, 50_000_000L, false)));
        accounts.add(Account.mortgage("9900112233", ANH_UID, "Vay thế chấp", loanTerms, primary,
                schedule.get(0).getDueDate(), schedule.get(0).getTotal()));
        accounts.add(Account.mortgage(MockBankStore.BIWEEKLY_LOAN_NUMBER, ANH_UID, MockBankStore.BIWEEKLY_LOAN_NAME,
                biweeklyTerms, primary, biweeklySchedule.get(0).getDueDate(), biweeklySchedule.get(0).getTotal()));
        accounts.add(Account.checking(MockBankStore.RECIPIENT_ACCOUNT_NUMBER, KHOA_UID, "Thanh toán chính",
                8_500_000L));
        accounts.add(Account.checking(MockBankStore.MAI_ACCOUNT_NUMBER, MAI_UID, "Thanh toán", 0L));
        for (Account account : accounts) {
            String ownerName = TextNormalizer.removeDiacritics(ownerNameOf(account, anh, khoa, mai))
                    .toUpperCase(Locale.ROOT);
            // Tài khoản mở tại chi nhánh Quận 1 (mẫu): màn chi tiết hiện chi nhánh mở
            Account withBranch = account.withOpening(null, SEED_BRANCH_ID);
            set(FirestoreMappers.ACCOUNTS + "/" + account.getNumber(), FirestoreMappers.accountDoc(withBranch, now));
            set(FirestoreMappers.ACCOUNT_DIRECTORY + "/" + account.getNumber(),
                    FirestoreMappers.directoryDoc(ownerName, account.getType(), account.getStatus(), "MAV"));
        }
        for (Installment installment : schedule) {
            set(FirestoreMappers.ACCOUNTS + "/9900112233/" + FirestoreMappers.INSTALLMENTS + "/" + installment.getNo(),
                    FirestoreMappers.installmentDoc(installment));
        }
        for (Installment installment : biweeklySchedule) {
            set(FirestoreMappers.ACCOUNTS + "/" + MockBankStore.BIWEEKLY_LOAN_NUMBER + "/"
                    + FirestoreMappers.INSTALLMENTS + "/" + installment.getNo(),
                    FirestoreMappers.installmentDoc(installment));
        }
        // Danh bạ Napas mô phỏng: tài khoản của ngân hàng khác (MAV đã có ở trên)
        for (AccountLookup entry : MockAccountDirectoryRepository.ENTRIES) {
            if (!"MAV".equals(entry.getBankCode())) {
                set(FirestoreMappers.ACCOUNT_DIRECTORY + "/" + entry.getAccountNumber(),
                        FirestoreMappers.directoryDoc(entry.getOwnerName(), AccountType.CHECKING,
                                AccountStatus.ACTIVE, entry.getBankCode()));
            }
        }

        // Lịch sử giao dịch mẫu của tài khoản thanh toán chính (khớp số dư, biểu đồ 6 tháng, sao kê)
        Map<String, String> owners = new HashMap<>();
        owners.put(primary, ANH_UID);
        for (Transaction line : new MockBankStore().getTransactions()) {
            if (!owners.containsKey(line.getAccountNumber())) {
                continue;
            }
            set(TransactionDocs.COLLECTION + "/" + line.getId(), TransactionDocs.toDoc(
                    Collections.singletonList(line), null, owners, ANH_UID, "seed", null));
        }

        Instant base = Instant.parse("2026-10-14T03:00:00Z");
        Beneficiary[] contacts = {
                new Beneficiary("b1", "MAV", MockBankStore.RECIPIENT_ACCOUNT_NUMBER, "Trần Minh Khoa",
                        base.minusSeconds(60L * 60 * 24 * 6)),
                new Beneficiary("b2", "VCB", "998877665544", "Lê Thu Hà", base.minusSeconds(60L * 60 * 24 * 7)),
                new Beneficiary("b3", "TCB", "01234567890", "Nguyễn Văn Nam", base.minusSeconds(60L * 60 * 24 * 9)),
                new Beneficiary("b4", "MB", "556677889900", "Phạm Khánh Linh", base.minusSeconds(60L * 60 * 24 * 12))};
        for (Beneficiary b : contacts) {
            set(FirestoreMappers.USERS + "/" + ANH_UID + "/" + FirestoreMappers.BENEFICIARIES + "/" + b.getId(),
                    FirestoreMappers.beneficiaryDoc(b.getBankCode(), b.getAccountNumber(), b.getName(), b.getAlias(),
                            b.getLastUsedAt()));
        }
        Notification[] notifications = {
                new Notification("n1", Notification.Type.TRANSFER_RECEIVED, "Nhận tiền thành công",
                        "Tài khoản 3344 ••• 334 +5.500.000 ₫ từ Lê Thu Hà.", at(today, 9, 5), false,
                        "account/" + primary),
                new Notification("n2", Notification.Type.SECURITY_ALERT, "Đăng nhập thiết bị mới",
                        "Tài khoản được đăng nhập trên Samsung A54. Nếu không phải bạn, hãy khóa ngay.",
                        at(today.minusDays(1), 20, 30), false, null),
                new Notification("n3", Notification.Type.TRANSFER_SENT, "Chuyển tiền thành công",
                        "Bạn đã chuyển 2.000.000 ₫ cho Trần Minh Khoa.", at(today.minusDays(2), 14, 20), true,
                        "account/" + primary),
                new Notification("n4", Notification.Type.SAVING_MATURED, "Tiết kiệm sắp đến hạn",
                        "Khoản tiết kiệm 6 tháng đáo hạn ngày " + DateUtils.formatDate(maturity) + ".",
                        at(today.minusDays(3), 8, 0), true, "account/5566001122"),
                new Notification("n5", Notification.Type.LOAN_DUE_SOON, "Nhắc kỳ trả nợ vay",
                        "Kỳ thanh toán tiếp theo vào " + DateUtils.formatDate(schedule.get(0).getDueDate()) + ".",
                        at(today.minusDays(4), 8, 0), true, "account/9900112233")};
        for (Notification n : notifications) {
            set(FirestoreMappers.USERS + "/" + ANH_UID + "/" + FirestoreMappers.NOTIFICATIONS + "/" + n.getId(),
                    FirestoreMappers.notificationDoc(n));
        }

        for (Bank bank : MockBankRepository.BANKS) {
            set(FirestoreMappers.BANKS + "/" + bank.getCode(), FirestoreMappers.bankDoc(bank));
        }
        for (Branch branch : new MockBranchRepository().getBranchesNow()) {
            set(FirestoreMappers.BRANCHES + "/" + branch.getId(), FirestoreMappers.branchDoc(branch));
        }
        double[][] rates = {{0, 0.5}, {1, 3.6}, {3, 4.6}, {6, 5.2}, {12, 5.8}};
        for (double[] rate : rates) {
            int term = (int) rate[0];
            set(FirestoreMappers.INTEREST_RATES + "/" + term,
                    FirestoreMappers.interestRateDoc(new InterestRate(term, rate[1], OFFICER_UID, now)));
        }
        set(FirestoreMappers.POLICY + "/" + FirestoreMappers.POLICY_DOC,
                FirestoreMappers.policyDoc(Policy.simulatedDefault()));
    }

    private void set(@NonNull String path, @NonNull Map<String, Object> data) {
        docs.add(new Object[]{path, data});
    }

    private static String ownerNameOf(@NonNull Account account, @NonNull Customer anh, @NonNull Customer khoa,
                                      @NonNull Customer mai) {
        String owner = account.getOwnerUid();
        if (owner.equals(khoa.getUid())) {
            return khoa.getFullName();
        }
        return owner.equals(mai.getUid()) ? mai.getFullName() : anh.getFullName();
    }

    private static Instant at(@NonNull LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(DateUtils.VIETNAM).toInstant();
    }

    /**
     * Hồ sơ khuôn mặt MẪU: vector ngẫu nhiên cố định theo CIF, cùng model và số chiều với model đang chạy. Không phải
     * mặt của ai nên dùng thử "sai mặt"; muốn thử "Khớp" thì cán bộ tạo lại khách bằng mặt người thử.
     */
    private static KycRecord syntheticKyc(String uid, String cif, Instant enrolledAt) {
        Random random = new Random(Long.parseLong(cif));
        float[] raw = new float[EMBEDDING_DIMENSION];
        for (int i = 0; i < raw.length; i++) {
            raw[i] = (float) random.nextGaussian();
        }
        return new KycRecord(uid, FaceMath.l2Normalize(raw), null, MODEL_VERSION, OFFICER_UID, enrolledAt);
    }

    // ---- JSON: Timestamp ghi thành {"__ts": "ISO-8601"} để script đổi lại thành Timestamp của Firestore ----

    private static void json(Object value, StringBuilder out) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Timestamp) {
            out.append("{\"__ts\": ").append(quote(((Timestamp) value).toDate().toInstant().toString())).append('}');
        } else if (value instanceof Map) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) value).entrySet()) {
                out.append(first ? "" : ", ").append(quote(String.valueOf(e.getKey()))).append(": ");
                json(e.getValue(), out);
                first = false;
            }
            out.append('}');
        } else if (value instanceof Iterable) {
            out.append('[');
            boolean first = true;
            for (Object item : (Iterable<?>) value) {
                out.append(first ? "" : ", ");
                json(item, out);
                first = false;
            }
            out.append(']');
        } else if (value instanceof float[]) {
            out.append('[');
            float[] a = (float[]) value;
            for (int i = 0; i < a.length; i++) {
                out.append(i == 0 ? "" : ", ").append(a[i]);
            }
            out.append(']');
        } else if (value instanceof double[]) {
            out.append('[');
            double[] a = (double[]) value;
            for (int i = 0; i < a.length; i++) {
                out.append(i == 0 ? "" : ", ").append(a[i]);
            }
            out.append(']');
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else {
            out.append(quote(value.toString()));
        }
    }

    private static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    b.append("\\\"");
                    break;
                case '\\':
                    b.append("\\\\");
                    break;
                case '\n':
                    b.append("\\n");
                    break;
                case '\r':
                    b.append("\\r");
                    break;
                case '\t':
                    b.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        return b.append('"').toString();
    }
}
