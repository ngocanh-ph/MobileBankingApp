package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.transaction.MonthlySummary;
import com.example.mobilebanking.domain.model.transaction.Transaction;

import java.util.Collection;
import java.util.List;

public interface TransactionRepository {

    /** Giao dịch gần nhất của một tài khoản, mới nhất trước, tối đa {@code limit} dòng. */
    @NonNull
    LiveData<Resource<List<Transaction>>> getRecentTransactions(@NonNull String accountNumber, int limit);

    /** Mọi giao dịch (mọi trạng thái) của các tài khoản đã cho, mới nhất trước; phát lại khi có giao dịch mới. */
    @NonNull
    LiveData<Resource<List<Transaction>>> getTransactionsOf(@NonNull Collection<String> accountNumbers);

    /** Ảnh chụp hiện tại mọi giao dịch của các tài khoản đã cho (dùng ở luồng nền, ví dụ dựng sao kê), cũ trước. */
    @NonNull
    List<Transaction> findTransactionsNow(@NonNull Collection<String> accountNumbers);

    /** Tổng thu/chi trong tháng hiện tại của tài khoản, TÍNH TỪ giao dịch thật. */
    @NonNull
    LiveData<Resource<MonthlySummary>> getMonthlySummary(@NonNull String accountNumber);
}
