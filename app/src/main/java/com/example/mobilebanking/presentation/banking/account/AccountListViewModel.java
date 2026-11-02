package com.example.mobilebanking.presentation.banking.account;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;
import com.example.mobilebanking.domain.repository.identity.AuthRepository;

import java.util.ArrayList;
import java.util.List;

/** Danh sách tài khoản có bộ lọc loại (Tất cả, Thanh toán, Tiết kiệm, Vay) và tổng tài sản. */
public class AccountListViewModel extends ViewModel {

    public enum Filter { ALL, CHECKING, SAVING, MORTGAGE }

    private final LiveData<Resource<List<Account>>> accounts;
    private final MutableLiveData<Filter> filter = new MutableLiveData<>(Filter.ALL);
    private final MediatorLiveData<List<Account>> visibleAccounts = new MediatorLiveData<>();
    private final LiveData<Long> totalAssets;

    public AccountListViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accountRepository) {
        User user = auth.getCurrentUser();
        MutableLiveData<String> ownerUid = new MutableLiveData<>();
        if (user != null) {
            ownerUid.setValue(user.getId());
        }
        accounts = Transformations.switchMap(ownerUid, accountRepository::getAccounts);

        visibleAccounts.addSource(accounts, resource -> recompute());
        visibleAccounts.addSource(filter, f -> recompute());

        // Tổng tài sản = thanh toán + tiết kiệm; dư nợ vay không cộng vào
        totalAssets = Transformations.map(accounts, resource -> {
            long total = 0;
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                for (Account account : resource.data) {
                    if (account.getType() != AccountType.MORTGAGE) {
                        total = Math.addExact(total, account.getBalance());
                    }
                }
            }
            return total;
        });
    }

    private void recompute() {
        Resource<List<Account>> resource = accounts.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        Filter current = filter.getValue() == null ? Filter.ALL : filter.getValue();
        List<Account> result = new ArrayList<>();
        for (Account account : resource.data) {
            if (matches(current, account.getType())) {
                result.add(account);
            }
        }
        visibleAccounts.setValue(result);
    }

    private static boolean matches(Filter filter, AccountType type) {
        switch (filter) {
            case CHECKING:
                return type == AccountType.CHECKING;
            case SAVING:
                return type == AccountType.SAVING;
            case MORTGAGE:
                return type == AccountType.MORTGAGE;
            default:
                return true;
        }
    }

    public LiveData<Resource<List<Account>>> getAccounts() {
        return accounts;
    }

    /** Danh sách đã lọc theo chip đang chọn; chỉ phát khi tải xong. */
    public LiveData<List<Account>> getVisibleAccounts() {
        return visibleAccounts;
    }

    public LiveData<Long> getTotalAssets() {
        return totalAssets;
    }

    public void setFilter(@NonNull Filter newFilter) {
        filter.setValue(newFilter);
    }

    @NonNull
    public Filter getFilter() {
        Filter current = filter.getValue();
        return current == null ? Filter.ALL : current;
    }
}
