package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.repository.AccountRepository;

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
}
