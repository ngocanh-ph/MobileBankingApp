package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Notification;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.TransferResult;

import java.time.LocalDate;
import java.util.function.Supplier;

/**
 * Sổ cái dùng cho mọi dòng tiền: đọc/ghi tài khoản, giao dịch, thông báo và kết quả theo txnId trong một khối nguyên tử.
 * Bản mock giữ trong bộ nhớ (khóa một lock); bản Firebase sẽ ánh xạ {@link #atomically} sang Firestore runTransaction
 * (Architecture mục 4, bước 5) để chống double spend (T4) và giao dịch trùng (T3).
 */
public interface TransferLedger {

    /** Chạy {@code work} nguyên tử: các thay đổi bên trong không bị giao dịch khác chen ngang. */
    <T> T atomically(@NonNull Supplier<T> work);

    /** Kết quả đã lưu của một txnId, null nếu chưa từng xử lý. */
    @Nullable
    TransferResult findResult(@NonNull String txnId);

    void saveResult(@NonNull TransferResult result);

    @Nullable
    Account findAccount(@NonNull String accountNumber);

    void saveAccount(@NonNull Account account);

    void addTransaction(@NonNull Transaction transaction);

    /** Dòng giao dịch theo id dòng (ví dụ "<txnId>-in"), null nếu chưa có; chống ghi trùng khi nạp tiền. */
    @Nullable
    Transaction findTransaction(@NonNull String id);

    void addNotification(@NonNull String ownerUid, @NonNull Notification notification);

    /** Số thứ tự kế tiếp trong ngày (bắt đầu từ 1) để tạo mã tham chiếu duy nhất. */
    int nextRefSequence(@NonNull LocalDate day);
}
