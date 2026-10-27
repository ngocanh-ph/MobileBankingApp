package com.example.mobilebanking.data.firebase;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.data.MockAccountDirectoryRepository;
import com.example.mobilebanking.data.MockAccountRepository;
import com.example.mobilebanking.data.MockBankRepository;
import com.example.mobilebanking.data.MockBankStore;
import com.example.mobilebanking.data.MockBranchRepository;
import com.example.mobilebanking.domain.loan.LoanSchedulers;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountLookup;
import com.example.mobilebanking.domain.model.AccountStatus;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.example.mobilebanking.domain.model.Branch;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.CustomerStatus;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.InterestRate;
import com.example.mobilebanking.domain.model.KycRecord;
import com.example.mobilebanking.domain.model.KycStatus;
import com.example.mobilebanking.domain.model.LoanTerms;
import com.example.mobilebanking.domain.model.Notification;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.RepaymentFrequency;
import com.example.mobilebanking.domain.model.RepaymentMethod;
import com.example.mobilebanking.domain.model.SavingTerms;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Nạp dữ liệu mẫu lên Firebase để demo: 1 cán bộ, 3 khách (tài khoản thanh toán, sổ tiết kiệm, khoản vay, tài khoản 150
 * triệu để thử sinh trắc học), banks, branches, interestRates (có kỳ hạn 0), policy/main, danh bạ, thông báo và danh bạ
 * Napas mô phỏng. CHỈ cho bản debug ({@link BuildConfig#DEBUG}); tài khoản và mật khẩu ghi ở đầu docs/TEST_CHECKLIST.md.
 *
 * <p>User Auth được tạo bằng FirebaseApp phụ nên chạy được khi chưa ai đăng nhập. Phần Firestore ghi bằng phiên hiện tại:
 * lần đầu cần Firestore ở "test mode" (hoặc đã đăng nhập cán bộ nếu đã dán firestore.rules), vì Security Rules không
 * cho tạo cán bộ đầu tiên từ client (bootstrap, xem Security and Data Model T2). Chạy lại được (ghi đè theo document id);
 * nhưng nạp lại sau khi đã dán firestore.rules sẽ bị từ chối ở số dư, đúng ý định của rules.
 */
public final class FirebaseSeeder {

    public static final String PASSWORD = "Mav@12345";
    public static final String OFFICER_LOGIN = "officer01";
    public static final String ANH_PHONE = "0901234567";
    public static final String KHOA_PHONE = "0933221100";
    public static final String MAI_PHONE = "0912345678";

    private static final int BATCH_LIMIT = 400;

    private final Context context;
    private final FirebaseFirestore db;
    private final StringBuilder report = new StringBuilder();
    private WriteBatch batch;
    private int pending;

    private FirebaseSeeder(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.db = FirebaseEnv.db();
    }

    /** Chạy ở luồng nền. Trả báo cáo từng bước; lỗi (mạng, quyền, user Auth đã đổi mật khẩu) ném RuntimeException. */
    @NonNull
    public static String run(@NonNull Context context) {
        if (!BuildConfig.DEBUG) {
            throw new IllegalStateException("Nạp dữ liệu mẫu chỉ có ở bản debug");
        }
        FirebaseSeeder seeder = new FirebaseSeeder(context);
        seeder.seed();
        return seeder.report.toString();
    }

    private void seed() {
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(DateUtils.VIETNAM);
        FirebaseAuth secondary = FirebaseEnv.secondaryAuth(context);

        String officerUid = ensureAuthUser(secondary, OFFICER_LOGIN);
        String anhUid = ensureAuthUser(secondary, ANH_PHONE);
        String khoaUid = ensureAuthUser(secondary, KHOA_PHONE);
        String maiUid = ensureAuthUser(secondary, MAI_PHONE);

        // ---- users, kyc ----
        Customer anh = new Customer(anhUid, "0012345", "Phạm Ngọc Anh", "079201001234", ANH_PHONE,
                LocalDate.of(2005, 11, 25), "12 Nguyễn Văn Linh, Q.7, TP.HCM", "anh.pham@email.com",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, at(LocalDate.of(2026, 9, 1), 9, 0), officerUid);
        Customer khoa = new Customer(khoaUid, "0012301", "Trần Minh Khoa", "079195004321", KHOA_PHONE,
                LocalDate.of(1995, 3, 14), "45 Lê Lợi, Q.1, TP.HCM", "", CustomerStatus.ACTIVE, KycStatus.ENROLLED,
                at(LocalDate.of(2026, 9, 5), 14, 30), officerUid);
        Customer mai = new Customer(maiUid, "0012346", "Đỗ Thị Mai", "079300112233", MAI_PHONE,
                LocalDate.of(2000, 1, 20), "8 Trần Hưng Đạo, Q.5, TP.HCM", "mai.do@email.com",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, at(today, 10, 15), officerUid);
        set(doc(FirestoreMappers.USERS, officerUid),
                FirestoreMappers.officerDoc("Trần Minh Quân", OFFICER_LOGIN, now));
        for (Customer customer : new Customer[]{anh, khoa}) {
            set(doc(FirestoreMappers.USERS, customer.getUid()), FirestoreMappers.customerDoc(customer, false));
            set(doc(FirestoreMappers.KYC, customer.getUid()), FirestoreMappers.kycDoc(syntheticKyc(customer.getUid(),
                    customer.getCif(), officerUid, customer.getCreatedAt())));
        }
        // Mai dùng "mật khẩu tạm": lần đăng nhập đầu bắt buộc đổi mật khẩu
        set(doc(FirestoreMappers.USERS, maiUid), FirestoreMappers.customerDoc(mai, true));
        set(doc(FirestoreMappers.KYC, maiUid), FirestoreMappers.kycStubDoc(officerUid, mai.getCreatedAt()));
        flush();
        line("users + kyc: 1 cán bộ, 3 khách (Anh và Khoa có vector giả lập, Mai chưa có khuôn mặt)");

        // ---- accounts + accountDirectory ----
        String primary = MockAccountRepository.PRIMARY_ACCOUNT_NUMBER;
        LocalDate maturity = today.plusDays(6);
        LocalDate firstDue = today.plusDays(28);
        LoanTerms loanTerms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, firstDue.minusMonths(1));
        List<Installment> schedule = LoanSchedulers.generate(loanTerms);
        LoanTerms biweeklyTerms = MockBankStore.biweeklyLoanTerms(today);
        List<Installment> biweeklySchedule = LoanSchedulers.generate(biweeklyTerms);
        List<Account> accounts = new ArrayList<>();
        accounts.add(Account.checking(primary, anhUid, "Thanh toán chính", 4_055_000L, AccountStatus.ACTIVE,
                50_000_000L, 100_000_000L, 0L, null));
        accounts.add(Account.checking("7788120944", anhUid, "Thanh toán phụ", 1_200_000L));
        accounts.add(Account.checking(MockAccountRepository.THIRD_CHECKING_NUMBER, anhUid, "Thanh toán dự phòng",
                150_000_000L));
        accounts.add(Account.saving("5566001122", anhUid, "Tiết kiệm 6 tháng", 50_000_000L, 5.2, 6, maturity,
                new SavingTerms(maturity.minusMonths(6), primary, 50_000_000L, false)));
        accounts.add(Account.mortgage("9900112233", anhUid, "Vay thế chấp", loanTerms, primary,
                schedule.get(0).getDueDate(), schedule.get(0).getTotal()));
        accounts.add(Account.mortgage(MockBankStore.BIWEEKLY_LOAN_NUMBER, anhUid, MockBankStore.BIWEEKLY_LOAN_NAME,
                biweeklyTerms, primary, biweeklySchedule.get(0).getDueDate(), biweeklySchedule.get(0).getTotal()));
        accounts.add(Account.checking(MockBankStore.RECIPIENT_ACCOUNT_NUMBER, khoaUid, "Thanh toán chính",
                8_500_000L));
        accounts.add(Account.checking(MockBankStore.MAI_ACCOUNT_NUMBER, maiUid, "Thanh toán", 0L));
        for (Account account : accounts) {
            String ownerName = TextNormalizer.removeDiacritics(ownerNameOf(account, anh, khoa, mai))
                    .toUpperCase(Locale.ROOT);
            set(doc(FirestoreMappers.ACCOUNTS, account.getNumber()), FirestoreMappers.accountDoc(account, now));
            set(doc(FirestoreMappers.ACCOUNT_DIRECTORY, account.getNumber()),
                    FirestoreMappers.directoryDoc(ownerName, account.getType(), account.getStatus(), "MAV"));
        }
        for (Installment installment : schedule) {
            set(db.collection(FirestoreMappers.ACCOUNTS).document("9900112233")
                            .collection(FirestoreMappers.INSTALLMENTS).document(String.valueOf(installment.getNo())),
                    FirestoreMappers.installmentDoc(installment));
        }
        for (Installment installment : biweeklySchedule) {
            set(db.collection(FirestoreMappers.ACCOUNTS).document(MockBankStore.BIWEEKLY_LOAN_NUMBER)
                            .collection(FirestoreMappers.INSTALLMENTS).document(String.valueOf(installment.getNo())),
                    FirestoreMappers.installmentDoc(installment));
        }
        // Danh bạ Napas mô phỏng: tài khoản của ngân hàng khác (MAV đã có ở trên)
        for (AccountLookup entry : MockAccountDirectoryRepository.ENTRIES) {
            if (!"MAV".equals(entry.getBankCode())) {
                set(doc(FirestoreMappers.ACCOUNT_DIRECTORY, entry.getAccountNumber()),
                        FirestoreMappers.directoryDoc(entry.getOwnerName(), com.example.mobilebanking.domain.model
                                .AccountType.CHECKING, AccountStatus.ACTIVE, entry.getBankCode()));
            }
        }
        flush();
        line("accounts + accountDirectory: " + accounts.size() + " tài khoản (3 thanh toán + 1 tiết kiệm + 2 vay (tháng "
                + "và 2 tuần) của Phạm Ngọc Anh, trong đó 150 triệu để thử sinh trắc học), "
                + (schedule.size() + biweeklySchedule.size()) + " kỳ trả nợ");

        // ---- lịch sử giao dịch mẫu của tài khoản thanh toán chính (khớp số dư, biểu đồ 6 tháng, sao kê) ----
        Map<String, String> owners = new java.util.HashMap<>();
        owners.put(primary, anhUid);
        int history = 0;
        for (Transaction line : new MockBankStore().getTransactions()) {
            if (!owners.containsKey(line.getAccountNumber())) {
                continue;
            }
            set(doc(TransactionDocs.COLLECTION, line.getId()), TransactionDocs.toDoc(
                    java.util.Collections.singletonList(line), null, owners, anhUid, "seed", null));
            history++;
        }
        flush();
        line("transactions: " + history + " giao dịch mẫu của tài khoản " + primary);

        // ---- beneficiaries, notifications của Phạm Ngọc Anh ----
        Instant base = Instant.parse("2026-10-14T03:00:00Z");
        Beneficiary[] contacts = {
                new Beneficiary("b1", "MAV", MockBankStore.RECIPIENT_ACCOUNT_NUMBER, "Trần Minh Khoa",
                        base.minusSeconds(60L * 60 * 24 * 6)),
                new Beneficiary("b2", "VCB", "998877665544", "Lê Thu Hà", base.minusSeconds(60L * 60 * 24 * 7)),
                new Beneficiary("b3", "TCB", "01234567890", "Nguyễn Văn Nam", base.minusSeconds(60L * 60 * 24 * 9)),
                new Beneficiary("b4", "MB", "556677889900", "Phạm Khánh Linh", base.minusSeconds(60L * 60 * 24 * 12))};
        for (Beneficiary b : contacts) {
            set(db.collection(FirestoreMappers.USERS).document(anhUid).collection(FirestoreMappers.BENEFICIARIES)
                            .document(b.getId()),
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
            set(db.collection(FirestoreMappers.USERS).document(anhUid).collection(FirestoreMappers.NOTIFICATIONS)
                    .document(n.getId()), FirestoreMappers.notificationDoc(n));
        }
        flush();
        line("beneficiaries: 4, notifications: 5 (của Phạm Ngọc Anh)");

        // ---- tham chiếu: banks, branches, interestRates (kể cả kỳ hạn 0), policy/main ----
        for (Bank bank : MockBankRepository.BANKS) {
            set(doc(FirestoreMappers.BANKS, bank.getCode()), FirestoreMappers.bankDoc(bank));
        }
        for (Branch branch : new MockBranchRepository().getBranchesNow()) {
            set(doc(FirestoreMappers.BRANCHES, branch.getId()), FirestoreMappers.branchDoc(branch));
        }
        double[][] rates = {{0, 0.5}, {1, 3.6}, {3, 4.6}, {6, 5.2}, {12, 5.8}};
        for (double[] rate : rates) {
            int term = (int) rate[0];
            set(doc(FirestoreMappers.INTEREST_RATES, String.valueOf(term)),
                    FirestoreMappers.interestRateDoc(new InterestRate(term, rate[1], officerUid, now)));
        }
        set(doc(FirestoreMappers.POLICY, FirestoreMappers.POLICY_DOC),
                FirestoreMappers.policyDoc(Policy.simulatedDefault()));
        flush();
        line("banks: " + MockBankRepository.BANKS.size() + ", branches: 6, interestRates: 5 (kỳ hạn 0 = không kỳ hạn)"
                + ", policy/main");
    }

    @NonNull
    private static String ownerNameOf(@NonNull Account account, @NonNull Customer anh, @NonNull Customer khoa,
                                      @NonNull Customer mai) {
        String owner = account.getOwnerUid();
        if (owner.equals(khoa.getUid())) {
            return khoa.getFullName();
        }
        return owner.equals(mai.getUid()) ? mai.getFullName() : anh.getFullName();
    }

    /** Tạo user Auth (hoặc lấy uid nếu đã có với đúng mật khẩu mẫu) bằng FirebaseApp phụ. */
    @NonNull
    private String ensureAuthUser(@NonNull FirebaseAuth secondary, @NonNull String loginId) {
        String email = LoginEmail.fromLoginId(loginId);
        try {
            String uid;
            try {
                AuthResult created = FirebaseEnv.await(secondary.createUserWithEmailAndPassword(email, PASSWORD));
                uid = created.getUser().getUid();
                line("Auth: tạo " + email);
            } catch (FirebaseDataException e) {
                if (!(e.getCause() instanceof FirebaseAuthUserCollisionException)) {
                    throw e;
                }
                // Đã có từ lần nạp trước: đăng nhập để lấy uid (cần còn đúng mật khẩu mẫu)
                AuthResult existing = FirebaseEnv.await(secondary.signInWithEmailAndPassword(email, PASSWORD));
                uid = existing.getUser().getUid();
                line("Auth: đã có " + email);
            }
            return uid;
        } finally {
            secondary.signOut();
        }
    }

    @NonNull
    private DocumentReference doc(@NonNull String collection, @NonNull String id) {
        return db.collection(collection).document(id);
    }

    private void set(@NonNull DocumentReference ref, @NonNull Map<String, Object> data) {
        if (batch == null) {
            batch = db.batch();
        }
        batch.set(ref, data);
        pending++;
        if (pending >= BATCH_LIMIT) {
            flush();
        }
    }

    private void flush() {
        if (batch != null && pending > 0) {
            FirebaseEnv.await(batch.commit());
        }
        batch = null;
        pending = 0;
    }

    private void line(@NonNull String text) {
        report.append("• ").append(text).append('\n');
    }

    @NonNull
    private static Instant at(@NonNull LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(DateUtils.VIETNAM).toInstant();
    }

    /**
     * Hồ sơ khuôn mặt MẪU: vector ngẫu nhiên cố định theo CIF, cùng model và số chiều với model đang chạy để so được. Đây
     * KHÔNG phải mặt của ai nên không khớp mặt thật nào: dùng thử "sai mặt" và "Chưa khớp". Muốn thử "Khớp" thì cán bộ
     * đăng ký lại khuôn mặt cho khách bằng mặt người thử (TEST_CHECKLIST mục J).
     */
    private static KycRecord syntheticKyc(String uid, String cif, String officerUid, Instant enrolledAt) {
        com.example.mobilebanking.domain.face.FaceEmbedder embedder =
                com.example.mobilebanking.core.ServiceLocator.faceEmbedder();
        int dimension = embedder.isAvailable() ? embedder.dimension() : 128;
        String modelVersion = embedder.isAvailable() ? embedder.modelVersion() : "seed-synthetic";
        java.util.Random random = new java.util.Random(Long.parseLong(cif));
        float[] raw = new float[dimension];
        for (int i = 0; i < dimension; i++) {
            raw[i] = (float) random.nextGaussian();
        }
        return new KycRecord(uid, com.example.mobilebanking.domain.face.FaceMath.l2Normalize(raw), null, modelVersion,
                officerUid, enrolledAt);
    }
}
