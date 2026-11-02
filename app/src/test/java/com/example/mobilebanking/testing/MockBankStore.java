package com.example.mobilebanking.testing;

import com.example.mobilebanking.domain.model.banking.Money;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.rules.banking.LoanSchedulers;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountStatus;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.LoanTerms;
import com.example.mobilebanking.domain.model.banking.RepaymentFrequency;
import com.example.mobilebanking.domain.model.banking.RepaymentMethod;
import com.example.mobilebanking.domain.model.banking.SavingTerms;
import com.example.mobilebanking.domain.model.banking.Notification;
import com.example.mobilebanking.domain.model.banking.Transaction;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kho dữ liệu mock DÙNG CHUNG toàn app và cũng là sổ cái của luồng chuyển tiền. Tài khoản, lịch sử giao dịch và
 * thông báo nằm ở đây; mỗi thay đổi được phát lại qua LiveData nên Home, danh sách tài khoản, lịch sử và thông báo
 * tự cập nhật sau khi chuyển tiền. Dữ liệu khớp Figma (Section 02, 03). Sẽ thay bằng Firestore + runTransaction.
 */
public class MockBankStore extends InMemoryTransferLedger {

    /** Chủ tài khoản của người nhận nội bộ trong danh bạ (Trần Minh Khoa). */
    public static final String RECIPIENT_UID = "cus-minhkhoa";
    public static final String RECIPIENT_ACCOUNT_NUMBER = "1122334455";
    /** Tài khoản thanh toán của khách mẫu Đỗ Thị Mai (cán bộ đã mở ở quầy, xem MockAuditLogRepository). */
    public static final String MAI_ACCOUNT_NUMBER = "6677889900";
    /** Khoản vay mẫu trả MỖI 2 TUẦN của khách mock (để demo kỳ BIWEEKLY mà không cần cán bộ lập khoản mới). */
    public static final String BIWEEKLY_LOAN_NUMBER = "9900445566";
    public static final String BIWEEKLY_LOAN_NAME = "Vay tiêu dùng (mỗi 2 tuần)";

    /** Điều khoản khoản vay mẫu BIWEEKLY: kỳ đầu đến hạn sau 10 ngày. */
    @NonNull
    public static LoanTerms biweeklyLoanTerms(@NonNull LocalDate today) {
        return new LoanTerms(120_000_000L, 9.0, 2, RepaymentMethod.ANNUITY, RepaymentFrequency.BIWEEKLY,
                today.plusDays(10).minusWeeks(2));
    }

    private final MutableLiveData<List<Account>> accountsLive;
    private final MutableLiveData<List<Transaction>> transactionsLive;
    private final Map<String, MutableLiveData<List<Notification>>> notificationsLive = new HashMap<>();

    public MockBankStore() {
        String customer = MockAuthRepository.CUSTOMER_UID;
        // Tài khoản của khách mock. Chính: hạn mức khách tự đặt thấp hơn policy (50 triệu/giao dịch, 100 triệu/ngày)
        seedAccount(Account.checking(MockAccountRepository.PRIMARY_ACCOUNT_NUMBER, customer, "Thanh toán chính",
                4_055_000L, AccountStatus.ACTIVE, 50_000_000L, 100_000_000L, 0L, null));
        seedAccount(Account.checking("7788120944", customer, "Thanh toán phụ", 1_200_000L));
        // Tài khoản đủ tiền để thử chuyển khoản lớn (sinh trắc học): hạn mức mặc định 500 triệu/1 tỷ
        seedAccount(Account.checking(MockAccountRepository.THIRD_CHECKING_NUMBER, customer, "Thanh toán dự phòng",
                150_000_000L));
        // Sổ tiết kiệm và khoản vay mẫu đặt theo ngày hiện tại để luôn giống Figma ("Còn 6 ngày đến hạn", kỳ 1 sắp tới)
        LocalDate today = LocalDate.now(DateUtils.VIETNAM);
        String primaryNumber = MockAccountRepository.PRIMARY_ACCOUNT_NUMBER;
        LocalDate maturity = today.plusDays(6);
        seedAccount(Account.saving("5566001122", customer, "Tiết kiệm 6 tháng", 50_000_000L, 5.2, 6, maturity,
                new SavingTerms(maturity.minusMonths(6), primaryNumber, 50_000_000L, false)));
        LocalDate firstDue = today.plusDays(28);
        LoanTerms loanTerms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, firstDue.minusMonths(1));
        List<Installment> loanSchedule = LoanSchedulers.generate(loanTerms);
        seedAccount(Account.mortgage("9900112233", customer, "Vay thế chấp", loanTerms, primaryNumber,
                loanSchedule.get(0).getDueDate(), loanSchedule.get(0).getTotal()));
        saveInstallments("9900112233", loanSchedule);
        LoanTerms biweeklyTerms = biweeklyLoanTerms(today);
        List<Installment> biweeklySchedule = LoanSchedulers.generate(biweeklyTerms);
        seedAccount(Account.mortgage(BIWEEKLY_LOAN_NUMBER, customer, BIWEEKLY_LOAN_NAME, biweeklyTerms, primaryNumber,
                biweeklySchedule.get(0).getDueDate(), biweeklySchedule.get(0).getTotal()));
        saveInstallments(BIWEEKLY_LOAN_NUMBER, biweeklySchedule);
        // Tài khoản của Trần Minh Khoa (người nhận nội bộ trong danh bạ), nhận được tiền khi chuyển nội bộ
        seedAccount(Account.checking(RECIPIENT_ACCOUNT_NUMBER, RECIPIENT_UID, "Thanh toán chính", 8_500_000L));

        // Khách mẫu của cán bộ: Đỗ Thị Mai đã có tài khoản thanh toán (số dư 0)
        seedAccount(Account.checking(MAI_ACCOUNT_NUMBER, MockCustomerRepository.MAI_UID, "Thanh toán", 0L));

        // Giao dịch của tài khoản thanh toán chính: tháng này khớp danh sách Figma (Lịch sử giao dịch) và các tháng trước
        // để biểu đồ 6 tháng có dữ liệu. Số dư hiện tại 4.055.000 luôn khớp (xem StatementBuilder suy ngược số dư).
        String primary = primaryNumber;
        YearMonth thisMonth = YearMonth.from(today);
        seedTx("txn-m0-salary", primary, Transaction.Type.DEPOSIT, Transaction.Direction.IN, "Lương tháng",
                8_000_000L, thisMonth, 1, 8, 30, today);
        seedTx("txn-006", primary, Transaction.Type.CHECKOUT, Transaction.Direction.OUT, "Vé phim", 190_000L,
                thisMonth, 1, 18, 45, today);
        seedTx("txn-005", primary, Transaction.Type.DEPOSIT, Transaction.Direction.IN, "Nạp qua VNPay", 2_000_000L,
                thisMonth, 2, 20, 30, today);
        seedTx("txn-004", primary, Transaction.Type.TOPUP, Transaction.Direction.OUT, "Nạp điện thoại", 100_000L,
                thisMonth, 3, 8, 12, today);
        seedTx("txn-m0-shop", primary, Transaction.Type.CHECKOUT, Transaction.Direction.OUT, "Mua sắm trực tuyến",
                6_500_000L, thisMonth, 4, 21, 5, today);
        seedTx("txn-001", primary, Transaction.Type.BILL_PAYMENT, Transaction.Direction.OUT, "Tiền điện EVN",
                842_000L, thisMonth, 5, 19, 2, today);
        seedTx("txn-m0-net", primary, Transaction.Type.BILL_PAYMENT, Transaction.Direction.OUT, "Internet FPT",
                1_500_000L, thisMonth, 6, 9, 15, today);
        seedTx("txn-002", primary, Transaction.Type.TRANSFER_INTERNAL, Transaction.Direction.IN, "Nhận từ Lê Thu Hà",
                5_500_000L, thisMonth, 7, 9, 5, today);
        seedTx("txn-003", primary, Transaction.Type.TRANSFER_INTERNAL, Transaction.Direction.OUT,
                "Chuyển cho Minh Khoa", 2_000_000L, thisMonth, 8, 14, 20, today);
        seedTx("txn-m0-water", primary, Transaction.Type.BILL_PAYMENT, Transaction.Direction.OUT, "Tiền nước",
                1_350_000L, thisMonth, 9, 10, 40, today);
        for (int back = 1; back <= 5; back++) {
            YearMonth month = thisMonth.minusMonths(back);
            long bill = 700_000L + 25_000L * back;
            String key = "txn-h" + back + "-";
            seedTx(key + "salary", primary, Transaction.Type.DEPOSIT, Transaction.Direction.IN, "Lương tháng",
                    8_000_000L, month, 1, 8, 30, today);
            seedTx(key + "rent", primary, Transaction.Type.TRANSFER_INTERNAL, Transaction.Direction.OUT,
                    "Chuyển cho Minh Khoa", 5_000_000L, month, 10, 14, 20, today);
            seedTx(key + "bill", primary, Transaction.Type.BILL_PAYMENT, Transaction.Direction.OUT, "Tiền điện EVN",
                    bill, month, 12, 19, 2, today);
            seedTx(key + "topup", primary, Transaction.Type.TOPUP, Transaction.Direction.OUT, "Nạp điện thoại",
                    100_000L, month, 14, 8, 12, today);
            seedTx(key + "shop", primary, Transaction.Type.CHECKOUT, Transaction.Direction.OUT, "Mua sắm trực tuyến",
                    2_900_000L - bill, month, 20, 21, 5, today);
        }

        // Thông báo của khách mock: 2 chưa đọc (nhận tiền hôm nay, đăng nhập thiết bị mới hôm qua) và 3 đã đọc
        seedNotification(customer, new Notification("n1", Notification.Type.TRANSFER_RECEIVED, "Nhận tiền thành công",
                "Tài khoản 3344 ••• 334 +5.500.000 ₫ từ Lê Thu Hà.", at(today, 9, 5), false,
                "account/" + primary));
        seedNotification(customer, new Notification("n2", Notification.Type.SECURITY_ALERT, "Đăng nhập thiết bị mới",
                "Tài khoản được đăng nhập trên Samsung A54. Nếu không phải bạn, hãy khóa ngay.",
                at(today.minusDays(1), 20, 30), false, null));
        seedNotification(customer, new Notification("n3", Notification.Type.TRANSFER_SENT, "Chuyển tiền thành công",
                "Bạn đã chuyển 2.000.000 ₫ cho Trần Minh Khoa.", at(today.minusDays(2), 14, 20), true,
                "account/" + primary));
        seedNotification(customer, new Notification("n4", Notification.Type.SAVING_MATURED, "Tiết kiệm sắp đến hạn",
                "Khoản tiết kiệm 6 tháng đáo hạn ngày " + DateUtils.formatDate(maturity) + ".",
                at(today.minusDays(3), 8, 0), true, "account/5566001122"));
        seedNotification(customer, new Notification("n5", Notification.Type.LOAN_DUE_SOON, "Nhắc kỳ trả nợ vay",
                "Kỳ thanh toán tiếp theo vào " + DateUtils.formatDate(loanSchedule.get(0).getDueDate())
                        + ", số tiền " + com.example.mobilebanking.domain.model.banking.Money.format(loanSchedule.get(0).getTotal())
                        + ".", at(today.minusDays(4), 8, 0), true, "account/9900112233"));

        accountsLive = new MutableLiveData<>(getAccounts());
        transactionsLive = new MutableLiveData<>(getTransactions());
    }

    private int seedRefCounter = 900;

    /** Giao dịch mẫu của tháng {@code month} vào ngày {@code day} (không vượt hôm nay); mã tham chiếu mẫu không trùng mã thật. */
    private void seedTx(String id, String account, Transaction.Type type, Transaction.Direction direction,
                        String description, long amount, YearMonth month, int day, int hour, int minute,
                        LocalDate today) {
        LocalDate date = month.atDay(Math.min(day, month.lengthOfMonth()));
        if (date.isAfter(today)) {
            date = today;
        }
        String ref = "MAV" + java.time.format.DateTimeFormatter.BASIC_ISO_DATE.format(date) + (seedRefCounter++);
        seedTransaction(new Transaction.Builder(id, account, type, direction, description, amount,
                Transaction.Status.SUCCESS, at(date, hour, minute)).refCode(ref).build());
    }

    private static Instant at(LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(DateUtils.VIETNAM).toInstant();
    }

    private static Instant vn(int year, int month, int day, int hour, int minute) {
        return at(LocalDate.of(year, month, day), hour, minute);
    }

    /** Lưu lịch trả nợ của khoản vay (tạo một lần lúc cán bộ lập khoản vay). */
    public void putInstallments(@NonNull String accountNumber, @NonNull List<Installment> schedule) {
        saveInstallments(accountNumber, schedule);
    }

    /** Lịch trả nợ của khoản vay; rỗng nếu không có. */
    @NonNull
    public List<Installment> getInstallments(@NonNull String accountNumber) {
        return findInstallments(accountNumber);
    }

    /** Danh sách tài khoản của mọi chủ sở hữu; mỗi lần đổi số dư/hạn mức thì phát lại. */
    @NonNull
    public LiveData<List<Account>> accountsLive() {
        return accountsLive;
    }

    @NonNull
    public LiveData<List<Transaction>> transactionsLive() {
        return transactionsLive;
    }

    /** Thông báo của một người dùng, mới nhất trước. */
    @NonNull
    public synchronized LiveData<List<Notification>> notificationsLive(@NonNull String ownerUid) {
        return notificationsLiveFor(ownerUid);
    }

    private MutableLiveData<List<Notification>> notificationsLiveFor(String ownerUid) {
        MutableLiveData<List<Notification>> live = notificationsLive.get(ownerUid);
        if (live == null) {
            live = new MutableLiveData<>(getNotifications(ownerUid));
            notificationsLive.put(ownerUid, live);
        }
        return live;
    }

    @Override
    protected void onAccountsChanged() {
        if (accountsLive != null) {
            accountsLive.postValue(getAccounts());
        }
    }

    @Override
    protected void onTransactionsChanged() {
        if (transactionsLive != null) {
            transactionsLive.postValue(getTransactions());
        }
    }

    @Override
    protected void onNotificationsChanged(@NonNull String ownerUid) {
        MutableLiveData<List<Notification>> live;
        synchronized (this) {
            live = notificationsLiveFor(ownerUid);
        }
        live.postValue(getNotifications(ownerUid));
    }
}
