package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.MonthlySummary;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.repository.TransactionRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lịch sử giao dịch lấy từ {@link MockBankStore}: giao dịch mới sau khi chuyển tiền tự xuất hiện ở Home và Chi tiết
 * tài khoản. Tổng thu/chi tháng vẫn là số cố định theo Figma (xem docs/BACKLOG.md).
 */
public class MockTransactionRepository implements TransactionRepository {

    private final MockBankStore store;

    public MockTransactionRepository(@NonNull MockBankStore store) {
        this.store = store;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Transaction>>> getRecentTransactions(@NonNull String accountNumber, int limit) {
        return Transformations.map(store.transactionsLive(), all -> {
            List<Transaction> result = new ArrayList<>();
            for (Transaction transaction : all) {
                if (transaction.getAccountNumber().equals(accountNumber)) {
                    result.add(transaction);
                }
            }
            result.sort(Comparator.comparing(Transaction::getCreatedAt).reversed());
            return Resource.success(result.size() > limit ? new ArrayList<>(result.subList(0, limit)) : result);
        });
    }

    @NonNull
    @Override
    public LiveData<Resource<MonthlySummary>> getMonthlySummary(@NonNull String accountNumber) {
        // Số liệu tháng lấy đúng theo Figma (chưa tính từ giao dịch vì dữ liệu mock còn ít)
        return MockAsync.run(() -> Resource.success(MockAccountRepository.PRIMARY_ACCOUNT_NUMBER.equals(accountNumber)
                ? new MonthlySummary(18_548_990L, 9_230_000L)
                : new MonthlySummary(0L, 0L)));
    }
}
