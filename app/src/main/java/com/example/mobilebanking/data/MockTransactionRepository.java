package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.MonthlySummary;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.repository.TransactionRepository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Giao dịch mock khớp Figma, chỉ có ở tài khoản thanh toán chính. */
public class MockTransactionRepository implements TransactionRepository {

    private static final String ACCOUNT = MockAccountRepository.PRIMARY_ACCOUNT_NUMBER;

    private final List<Transaction> transactions = Collections.unmodifiableList(Arrays.asList(
            new Transaction("txn-003", ACCOUNT, Transaction.Type.TRANSFER_INTERNAL, Transaction.Direction.OUT,
                    "Chuyển cho Minh Khoa", 2_000_000L, Transaction.Status.SUCCESS, vn(2026, 10, 8, 14, 20)),
            new Transaction("txn-002", ACCOUNT, Transaction.Type.TRANSFER_INTERNAL, Transaction.Direction.IN,
                    "Nhận từ Lê Thu Hà", 5_500_000L, Transaction.Status.SUCCESS, vn(2026, 10, 7, 9, 5)),
            new Transaction("txn-001", ACCOUNT, Transaction.Type.BILL_PAYMENT, Transaction.Direction.OUT,
                    "Tiền điện EVN", 842_000L, Transaction.Status.SUCCESS, vn(2026, 10, 5, 19, 2))));

    private static Instant vn(int year, int month, int day, int hour, int minute) {
        return LocalDateTime.of(year, month, day, hour, minute).atZone(DateUtils.VIETNAM).toInstant();
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Transaction>>> getRecentTransactions(@NonNull String accountNumber, int limit) {
        return MockAsync.run(() -> {
            List<Transaction> result = new ArrayList<>();
            for (Transaction transaction : transactions) {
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
        return MockAsync.run(() -> Resource.success(ACCOUNT.equals(accountNumber)
                ? new MonthlySummary(18_548_990L, 9_230_000L)
                : new MonthlySummary(0L, 0L)));
    }
}
