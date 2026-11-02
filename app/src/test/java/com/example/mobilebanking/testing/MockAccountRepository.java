package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * Tài khoản mock lấy từ {@link MockBankStore} (dữ liệu khớp Figma Section 02) nên tự cập nhật khi số dư đổi
 * sau chuyển tiền. Chỉ khách hàng mock có tài khoản; cán bộ không có.
 */
public class MockAccountRepository implements AccountRepository {

    public static final String CUSTOMER_UID = MockAuthRepository.CUSTOMER_UID;
    /** Tài khoản thanh toán chính (hiển thị ở Home). */
    public static final String PRIMARY_ACCOUNT_NUMBER = "3344345334";
    /** Tài khoản thanh toán thứ ba (số dư 150 triệu) dùng để thử chuyển khoản lớn. */
    public static final String THIRD_CHECKING_NUMBER = "5588776611";

    private final MockBankStore store;

    public MockAccountRepository(@NonNull MockBankStore store) {
        this.store = store;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid) {
        return Transformations.map(store.accountsLive(), all -> {
            List<Account> result = new ArrayList<>();
            for (Account account : all) {
                if (account.getOwnerUid().equals(ownerUid)) {
                    result.add(account);
                }
            }
            return Resource.success(result);
        });
    }

    @NonNull
    @Override
    public LiveData<Resource<Account>> getAccount(@NonNull String accountNumber) {
        return Transformations.map(store.accountsLive(), all -> {
            for (Account account : all) {
                if (account.getNumber().equals(accountNumber)) {
                    return Resource.success(account);
                }
            }
            return Resource.error("Không tìm thấy tài khoản.");
        });
    }

    @NonNull
    @Override
    public LiveData<List<Account>> accountsLive() {
        return store.accountsLive();
    }

    @Nullable
    @Override
    public Account findAccountNow(@NonNull String accountNumber) {
        return store.findAccount(accountNumber);
    }

    @NonNull
    @Override
    public List<Account> getAllAccountsNow() {
        return new ArrayList<>(store.getAccounts());
    }

    @NonNull
    @Override
    public List<Account> findAccountsByOwner(@NonNull String ownerUid) {
        List<Account> result = new ArrayList<>();
        for (Account account : store.getAccounts()) {
            if (account.getOwnerUid().equals(ownerUid)) {
                result.add(account);
            }
        }
        return result;
    }

    @Override
    public boolean createAccount(@NonNull Account account) {
        // Kiểm tra trùng và ghi trong cùng một khóa để hai lần mở song song không cùng lấy một số
        return store.atomically(() -> {
            if (store.findAccount(account.getNumber()) != null) {
                return false;
            }
            store.saveAccount(account);
            return true;
        });
    }

    @Override
    public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> installments) {
        store.putInstallments(accountNumber, installments);
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Installment>>> getInstallments(@NonNull String accountNumber) {
        return MockAsync.run(() -> Resource.success(store.getInstallments(accountNumber)));
    }
}
