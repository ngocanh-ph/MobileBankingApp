package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.MonthlySummary;
import com.example.mobilebanking.domain.model.Transaction;

import java.util.List;

public interface TransactionRepository {

    /** Giao dịch gần nhất của một tài khoản, mới nhất trước, tối đa {@code limit} dòng. */
    @NonNull
    LiveData<Resource<List<Transaction>>> getRecentTransactions(@NonNull String accountNumber, int limit);

    /** Tổng thu/chi trong tháng hiện tại của tài khoản. */
    @NonNull
    LiveData<Resource<MonthlySummary>> getMonthlySummary(@NonNull String accountNumber);
}
