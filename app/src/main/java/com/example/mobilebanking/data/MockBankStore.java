package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountStatus;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.Notification;
import com.example.mobilebanking.domain.model.Transaction;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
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

    private final MutableLiveData<List<Account>> accountsLive;
    private final MutableLiveData<List<Transaction>> transactionsLive;
    private final Map<String, MutableLiveData<List<Notification>>> notificationsLive = new HashMap<>();
    private final Map<String, List<Installment>> installments = new HashMap<>();

    public MockBankStore() {
        String customer = MockAuthRepository.CUSTOMER_UID;
        // Tài khoản của khách mock. Chính: hạn mức khách tự đặt thấp hơn policy (50 triệu/giao dịch, 100 triệu/ngày)
        seedAccount(Account.checking(MockAccountRepository.PRIMARY_ACCOUNT_NUMBER, customer, "Thanh toán chính",
                4_055_000L, AccountStatus.ACTIVE, 50_000_000L, 100_000_000L, 0L, null));
        seedAccount(Account.checking("7788120944", customer, "Thanh toán phụ", 1_200_000L));
        // Tài khoản đủ tiền để thử chuyển khoản lớn (sinh trắc học): hạn mức mặc định 500 triệu/1 tỷ
        seedAccount(Account.checking(MockAccountRepository.THIRD_CHECKING_NUMBER, customer, "Thanh toán dự phòng",
                150_000_000L));
        seedAccount(Account.saving("5566001122", customer, "Tiết kiệm 6 tháng", 50_000_000L, 5.2, 6,
                LocalDate.of(2026, 10, 15)));
        seedAccount(Account.mortgage("9900112233", customer, "Vay thế chấp", 850_000_000L, 8.5,
                LocalDate.of(2026, 11, 15), 9_820_000L));
        // Tài khoản của Trần Minh Khoa (người nhận nội bộ trong danh bạ), nhận được tiền khi chuyển nội bộ
        seedAccount(Account.checking(RECIPIENT_ACCOUNT_NUMBER, RECIPIENT_UID, "Thanh toán chính", 8_500_000L));

        // Khách mẫu của cán bộ: Đỗ Thị Mai đã có tài khoản thanh toán (số dư 0)
        seedAccount(Account.checking(MAI_ACCOUNT_NUMBER, MockCustomerRepository.MAI_UID, "Thanh toán", 0L));

        // Giao dịch của tài khoản thanh toán chính (khớp Figma)
        String primary = MockAccountRepository.PRIMARY_ACCOUNT_NUMBER;
        seedTransaction(new Transaction("txn-003", primary, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.OUT, "Chuyển cho Minh Khoa", 2_000_000L, Transaction.Status.SUCCESS,
                vn(2026, 10, 8, 14, 20)));
        seedTransaction(new Transaction("txn-002", primary, Transaction.Type.TRANSFER_INTERNAL,
                Transaction.Direction.IN, "Nhận từ Lê Thu Hà", 5_500_000L, Transaction.Status.SUCCESS,
                vn(2026, 10, 7, 9, 5)));
        seedTransaction(new Transaction("txn-001", primary, Transaction.Type.BILL_PAYMENT,
                Transaction.Direction.OUT, "Tiền điện EVN", 842_000L, Transaction.Status.SUCCESS,
                vn(2026, 10, 5, 19, 2)));

        // Thông báo của khách mock: 2 chưa đọc (nhận tiền hôm nay, đăng nhập thiết bị mới hôm qua) và 3 đã đọc
        LocalDate today = LocalDate.now(DateUtils.VIETNAM);
        seedNotification(customer, new Notification("n1", Notification.Type.TRANSFER_RECEIVED, "Nhận tiền thành công",
                "Tài khoản 3344 ••• 334 +5.500.000 ₫ từ Lê Thu Hà.", at(today, 9, 5), false,
                "account/" + primary));
        seedNotification(customer, new Notification("n2", Notification.Type.SECURITY_ALERT, "Đăng nhập thiết bị mới",
                "Tài khoản được đăng nhập trên Samsung A54. Nếu không phải bạn, hãy khóa ngay.",
                at(today.minusDays(1), 20, 30), false, null));
        seedNotification(customer, new Notification("n3", Notification.Type.TRANSFER_SENT, "Chuyển tiền thành công",
                "Bạn đã chuyển 2.000.000 ₫ cho Trần Minh Khoa.", vn(2026, 10, 8, 14, 20), true, "account/" + primary));
        seedNotification(customer, new Notification("n4", Notification.Type.SAVING_MATURED, "Tiết kiệm sắp đến hạn",
                "Khoản tiết kiệm 6 tháng đáo hạn ngày 15/10/2026.", vn(2026, 10, 5, 8, 0), true,
                "account/5566001122"));
        seedNotification(customer, new Notification("n5", Notification.Type.LOAN_DUE_SOON, "Nhắc kỳ trả nợ vay",
                "Kỳ thanh toán tiếp theo vào 15/11/2026, số tiền 9.820.000 ₫.", vn(2026, 10, 3, 8, 0), true,
                "account/9900112233"));

        accountsLive = new MutableLiveData<>(getAccounts());
        transactionsLive = new MutableLiveData<>(getTransactions());
    }

    private static Instant at(LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(DateUtils.VIETNAM).toInstant();
    }

    private static Instant vn(int year, int month, int day, int hour, int minute) {
        return at(LocalDate.of(year, month, day), hour, minute);
    }

    /** Lưu lịch trả nợ của khoản vay (tạo một lần lúc cán bộ lập khoản vay). */
    public void putInstallments(@NonNull String accountNumber, @NonNull List<Installment> schedule) {
        synchronized (installments) {
            installments.put(accountNumber, new ArrayList<>(schedule));
        }
    }

    /** Lịch trả nợ của khoản vay; rỗng nếu không có. */
    @NonNull
    public List<Installment> getInstallments(@NonNull String accountNumber) {
        synchronized (installments) {
            List<Installment> list = installments.get(accountNumber);
            return list == null ? new ArrayList<>() : new ArrayList<>(list);
        }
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
