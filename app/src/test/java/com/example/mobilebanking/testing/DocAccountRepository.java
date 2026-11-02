package com.example.mobilebanking.testing;

import com.example.mobilebanking.data.firebase.DocRunner;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** AccountRepository đọc từ Firestore giả (chỉ các hàm đồng bộ mà use case dòng tiền cần). */
public final class DocAccountRepository implements AccountRepository {

    private final DocRunner runner;

    public DocAccountRepository(DocRunner runner) {
        this.runner = runner;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid) {
        return null;
    }

    @NonNull
    @Override
    public LiveData<Resource<Account>> getAccount(@NonNull String accountNumber) {
        return null;
    }

    @NonNull
    @Override
    public LiveData<List<Account>> accountsLive() {
        return null;
    }

    @Nullable
    @Override
    public Account findAccountNow(@NonNull String accountNumber) {
        Map<String, Object> doc = runner.read("accounts/" + accountNumber);
        return doc == null ? null : FirestoreMappers.account(accountNumber, doc);
    }

    @NonNull
    @Override
    public List<Account> findAccountsByOwner(@NonNull String ownerUid) {
        List<Account> result = new ArrayList<>();
        for (Account account : getAllAccountsNow()) {
            if (account.getOwnerUid().equals(ownerUid)) {
                result.add(account);
            }
        }
        return result;
    }

    @NonNull
    @Override
    public List<Account> getAllAccountsNow() {
        List<Account> result = new ArrayList<>();
        for (DocRunner.Entry entry : runner.list("accounts")) {
            Account account = FirestoreMappers.account(entry.id, entry.data);
            if (account != null) {
                result.add(account);
            }
        }
        return result;
    }

    @Override
    public boolean createAccount(@NonNull Account account) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> installments) {
        throw new UnsupportedOperationException();
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Installment>>> getInstallments(@NonNull String accountNumber) {
        return null;
    }
}
