package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.loan.Installment;

import java.util.List;

public interface AccountRepository {

    /** Mọi tài khoản của chủ sở hữu, theo thứ tự hiển thị (thanh toán, tiết kiệm, vay). */
    @NonNull
    LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid);

    @NonNull
    LiveData<Resource<Account>> getAccount(@NonNull String accountNumber);

    // ---- Dành cho cán bộ: mở tài khoản, lập khoản vay. Đồng bộ, gọi từ use case ở luồng nền ----

    /** Mọi tài khoản của mọi khách (cán bộ xem tổng quan); phát lại mỗi khi có thay đổi. */
    @NonNull
    LiveData<List<Account>> accountsLive();

    /** Ảnh chụp hiện tại của một tài khoản, null nếu chưa có số này. */
    @Nullable
    Account findAccountNow(@NonNull String accountNumber);

    /** Ảnh chụp hiện tại các tài khoản của chủ sở hữu, theo thứ tự tạo. */
    @NonNull
    List<Account> findAccountsByOwner(@NonNull String ownerUid);

    /** Ảnh chụp hiện tại mọi tài khoản của mọi khách (cán bộ báo thông báo đổi lãi suất). */
    @NonNull
    List<Account> getAllAccountsNow();

    /** Thêm tài khoản mới (thanh toán, tiết kiệm hoặc vay); trả false nếu số tài khoản đã tồn tại. */
    boolean createAccount(@NonNull Account account);

    /**
     * Cán bộ đổi trạng thái tài khoản (khóa FROZEN, mở khóa ACTIVE, đóng CLOSED). Ghi cả accounts và
     * accountDirectory trong một batch; trả false nếu không có tài khoản. Chỉ đổi trạng thái, không động tới tiền.
     */
    default boolean updateStatus(@NonNull String accountNumber, @NonNull AccountStatus status) {
        throw new UnsupportedOperationException();
    }

    /** Lưu lịch trả nợ của một khoản vay (tạo một lần lúc lập khoản vay). */
    void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> installments);

    /** Lịch trả nợ của khoản vay; rỗng nếu tài khoản không phải khoản vay do cán bộ lập. */
    @NonNull
    LiveData<Resource<List<Installment>>> getInstallments(@NonNull String accountNumber);
}
