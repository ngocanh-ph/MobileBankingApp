package com.example.mobilebanking.presentation.banking.account;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.MonthlySummary;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;
import com.example.mobilebanking.domain.repository.banking.TransactionRepository;

import java.util.List;

/** Chi tiết một tài khoản: thông tin, thu/chi trong tháng và giao dịch gần đây. Gọi load() một lần. */
public class AccountDetailViewModel extends ViewModel {

    private static final int HISTORY_LIMIT = 10;

    private final MutableLiveData<String> accountNumber = new MutableLiveData<>();
    private final LiveData<Resource<Account>> account;
    private final LiveData<Resource<MonthlySummary>> summary;
    private final LiveData<Resource<List<Transaction>>> transactions;

    public AccountDetailViewModel(@NonNull AccountRepository accountRepository,
                                  @NonNull TransactionRepository transactionRepository) {
        account = Transformations.switchMap(accountNumber, accountRepository::getAccount);
        summary = Transformations.switchMap(accountNumber, transactionRepository::getMonthlySummary);
        transactions = Transformations.switchMap(accountNumber,
                number -> transactionRepository.getRecentTransactions(number, HISTORY_LIMIT));
    }

    /** Bỏ qua nếu đã tải đúng tài khoản này (xoay màn hình không tải lại). */
    public void load(@NonNull String number) {
        if (!number.equals(accountNumber.getValue())) {
            accountNumber.setValue(number);
        }
    }

    public LiveData<Resource<Account>> getAccount() {
        return account;
    }

    public LiveData<Resource<MonthlySummary>> getSummary() {
        return summary;
    }

    public LiveData<Resource<List<Transaction>>> getTransactions() {
        return transactions;
    }
}
