package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.TransferResult;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.Notification;
import com.example.mobilebanking.domain.model.banking.Transaction;

import java.time.LocalDate;
import java.util.List;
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

    /** Đã có thông báo với id này chưa (để việc tạo thông báo khi mở app không lặp lại). */
    boolean hasNotification(@NonNull String ownerUid, @NonNull String notificationId);

    /** Lịch trả nợ của khoản vay theo thứ tự kỳ; rỗng nếu không có. */
    @NonNull
    List<Installment> findInstallments(@NonNull String accountNumber);

    /** Ghi đè lịch trả nợ (tạo một lần lúc lập khoản vay, cập nhật khi trả nợ hoặc quá hạn). */
    void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> schedule);

    /** Số thứ tự kế tiếp trong ngày (bắt đầu từ 1) để tạo mã tham chiếu duy nhất. */
    int nextRefSequence(@NonNull LocalDate day);

    /**
     * Mã tham chiếu duy nhất cho giao dịch {@code txnId} trong ngày {@code day}, dạng MAVyyyyMMdd + số. Mặc định đánh
     * số thứ tự trong ngày; bản Firestore ghi đè để tránh một document bộ đếm bị mọi giao dịch tranh nhau.
     */
    @NonNull
    default String newRefCode(@NonNull LocalDate day, @NonNull String txnId) {
        return "MAV" + java.time.format.DateTimeFormatter.BASIC_ISO_DATE.format(day)
                + String.format(java.util.Locale.ROOT, "%03d", nextRefSequence(day));
    }
}
