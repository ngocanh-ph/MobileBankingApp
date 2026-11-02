package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.Notification;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.banking.TransferResult;
import com.example.mobilebanking.domain.repository.banking.TransferLedger;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Sổ cái giữ trong bộ nhớ, thuần Java (test được bằng JUnit): tài khoản, lịch sử giao dịch, thông báo theo người dùng,
 * kết quả theo txnId và bộ đếm mã tham chiếu theo ngày. {@link #atomically} khóa một lock chung nên các giao dịch
 * song song được xếp hàng. Lớp con ({@link MockBankStore}) ghi đè các hàm onXxxChanged để phát LiveData.
 */
public class InMemoryTransferLedger implements TransferLedger {

    private final Object lock = new Object();
    private final Map<String, Account> accounts = new LinkedHashMap<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final Map<String, List<Notification>> notifications = new HashMap<>();
    private final Map<String, TransferResult> results = new HashMap<>();
    private final Map<LocalDate, Integer> sequences = new HashMap<>();
    private final Map<String, List<Installment>> installments = new HashMap<>();

    @Override
    public <T> T atomically(@NonNull Supplier<T> work) {
        synchronized (lock) {
            return work.get();
        }
    }

    @Nullable
    @Override
    public TransferResult findResult(@NonNull String txnId) {
        synchronized (lock) {
            return results.get(txnId);
        }
    }

    @Override
    public void saveResult(@NonNull TransferResult result) {
        synchronized (lock) {
            results.put(result.getTxnId(), result);
        }
    }

    @Nullable
    @Override
    public Account findAccount(@NonNull String accountNumber) {
        synchronized (lock) {
            return accounts.get(accountNumber);
        }
    }

    @Override
    public void saveAccount(@NonNull Account account) {
        synchronized (lock) {
            accounts.put(account.getNumber(), account);
            onAccountsChanged();
        }
    }

    @Override
    public void addTransaction(@NonNull Transaction transaction) {
        synchronized (lock) {
            transactions.add(transaction);
            onTransactionsChanged();
        }
    }

    @Nullable
    @Override
    public Transaction findTransaction(@NonNull String id) {
        synchronized (lock) {
            for (Transaction transaction : transactions) {
                if (transaction.getId().equals(id)) {
                    return transaction;
                }
            }
            return null;
        }
    }

    @Override
    public void addNotification(@NonNull String ownerUid, @NonNull Notification notification) {
        synchronized (lock) {
            List<Notification> list = notifications.get(ownerUid);
            if (list == null) {
                list = new ArrayList<>();
                notifications.put(ownerUid, list);
            }
            list.add(0, notification);
            onNotificationsChanged(ownerUid);
        }
    }

    @Override
    public boolean hasNotification(@NonNull String ownerUid, @NonNull String notificationId) {
        synchronized (lock) {
            List<Notification> list = notifications.get(ownerUid);
            if (list != null) {
                for (Notification notification : list) {
                    if (notification.getId().equals(notificationId)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    @NonNull
    @Override
    public List<Installment> findInstallments(@NonNull String accountNumber) {
        synchronized (lock) {
            List<Installment> list = installments.get(accountNumber);
            return list == null ? new ArrayList<>() : new ArrayList<>(list);
        }
    }

    @Override
    public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> schedule) {
        synchronized (lock) {
            installments.put(accountNumber, new ArrayList<>(schedule));
        }
    }

    @Override
    public int nextRefSequence(@NonNull LocalDate day) {
        synchronized (lock) {
            int next = sequences.containsKey(day) ? sequences.get(day) + 1 : 1;
            sequences.put(day, next);
            return next;
        }
    }

    // ---- truy vấn cho repository mock và test ----

    /** Bản sao danh sách tài khoản hiện tại, theo thứ tự thêm vào. */
    @NonNull
    public List<Account> getAccounts() {
        synchronized (lock) {
            return new ArrayList<>(accounts.values());
        }
    }

    /** Bản sao toàn bộ lịch sử giao dịch (cũ trước, mới sau). */
    @NonNull
    public List<Transaction> getTransactions() {
        synchronized (lock) {
            return new ArrayList<>(transactions);
        }
    }

    /** Bản sao thông báo của một người dùng, mới nhất trước. */
    @NonNull
    public List<Notification> getNotifications(@NonNull String ownerUid) {
        synchronized (lock) {
            List<Notification> list = notifications.get(ownerUid);
            return list == null ? new ArrayList<>() : new ArrayList<>(list);
        }
    }

    /** Đánh dấu một thông báo đã đọc; trả false nếu không tìm thấy. */
    public boolean markNotificationRead(@NonNull String ownerUid, @NonNull String notificationId) {
        synchronized (lock) {
            List<Notification> list = notifications.get(ownerUid);
            if (list == null) {
                return false;
            }
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getId().equals(notificationId)) {
                    list.set(i, list.get(i).asRead());
                    onNotificationsChanged(ownerUid);
                    return true;
                }
            }
            return false;
        }
    }

    // ---- dữ liệu ban đầu (không phát sự kiện thay đổi) ----

    protected void seedAccount(@NonNull Account account) {
        synchronized (lock) {
            accounts.put(account.getNumber(), account);
        }
    }

    protected void seedTransaction(@NonNull Transaction transaction) {
        synchronized (lock) {
            transactions.add(transaction);
        }
    }

    /** Thêm thông báo ban đầu theo đúng thứ tự hiển thị (phần tử đầu là mới nhất). */
    protected void seedNotification(@NonNull String ownerUid, @NonNull Notification notification) {
        synchronized (lock) {
            List<Notification> list = notifications.get(ownerUid);
            if (list == null) {
                list = new ArrayList<>();
                notifications.put(ownerUid, list);
            }
            list.add(notification);
        }
    }

    protected void onAccountsChanged() {
    }

    protected void onTransactionsChanged() {
    }

    protected void onNotificationsChanged(@NonNull String ownerUid) {
    }

    /** Danh sách chỉ đọc các thông báo của mọi người dùng (dùng cho test kiểm tra tổng). */
    @NonNull
    public Map<String, List<Notification>> snapshotNotifications() {
        synchronized (lock) {
            Map<String, List<Notification>> copy = new HashMap<>();
            for (Map.Entry<String, List<Notification>> entry : notifications.entrySet()) {
                copy.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
            }
            return copy;
        }
    }
}
