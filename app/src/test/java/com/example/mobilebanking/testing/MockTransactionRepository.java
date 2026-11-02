package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.MonthlySummary;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.repository.banking.TransactionRepository;
import com.example.mobilebanking.domain.usecase.banking.StatsUseCase;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lịch sử giao dịch lấy từ {@link MockBankStore}: giao dịch mới sau khi chuyển tiền tự xuất hiện ở Home, Chi tiết tài
 * khoản và Lịch sử. Tổng thu/chi tháng tính từ chính các giao dịch này bằng {@link StatsUseCase}.
 */
public class MockTransactionRepository implements TransactionRepository {

    private final MockBankStore store;
    private final StatsUseCase stats;

    public MockTransactionRepository(@NonNull MockBankStore store, @NonNull StatsUseCase stats) {
        this.store = store;
        this.stats = stats;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Transaction>>> getRecentTransactions(@NonNull String accountNumber, int limit) {
        return Transformations.map(store.transactionsLive(), all -> {
            List<Transaction> result = forAccounts(all, Collections.singleton(accountNumber));
            return Resource.success(result.size() > limit ? new ArrayList<>(result.subList(0, limit)) : result);
        });
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Transaction>>> getTransactionsOf(@NonNull Collection<String> accountNumbers) {
        Set<String> wanted = new HashSet<>(accountNumbers);
        return Transformations.map(store.transactionsLive(), all -> Resource.success(forAccounts(all, wanted)));
    }

    @NonNull
    @Override
    public List<Transaction> findTransactionsNow(@NonNull Collection<String> accountNumbers) {
        List<Transaction> result = forAccounts(store.getTransactions(), new HashSet<>(accountNumbers));
        Collections.reverse(result); // cũ trước
        return result;
    }

    @NonNull
    @Override
    public LiveData<Resource<MonthlySummary>> getMonthlySummary(@NonNull String accountNumber) {
        return Transformations.map(store.transactionsLive(), all -> Resource.success(
                stats.monthSummary(Collections.singleton(accountNumber), all, stats.currentMonth())));
    }

    private static List<Transaction> forAccounts(List<Transaction> all, Set<String> accountNumbers) {
        List<Transaction> result = new ArrayList<>();
        for (Transaction transaction : all) {
            if (accountNumbers.contains(transaction.getAccountNumber())) {
                result.add(transaction);
            }
        }
        result.sort(Comparator.comparing(Transaction::getCreatedAt).reversed()
                .thenComparing(Transaction::getId, Comparator.reverseOrder()));
        return result;
    }
}
