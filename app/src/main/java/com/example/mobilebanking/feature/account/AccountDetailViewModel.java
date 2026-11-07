package com.example.mobilebanking.feature.account;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.repository.AccountRepository;

/** Chi tiết một tài khoản. Gọi load() một lần. */
public class AccountDetailViewModel extends ViewModel {

    private final MutableLiveData<String> accountNumber = new MutableLiveData<>();
    private final LiveData<Resource<Account>> account;

    public AccountDetailViewModel(@NonNull AccountRepository accountRepository) {
        account = Transformations.switchMap(accountNumber, accountRepository::getAccount);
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
}
