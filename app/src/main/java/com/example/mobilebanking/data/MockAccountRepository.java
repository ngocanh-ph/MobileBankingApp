package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.repository.AccountRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Tài khoản mock khớp Figma (Section 02): thanh toán chính, thanh toán phụ, tiết kiệm 6 tháng,
 * vay thế chấp. Chỉ khách hàng mock có tài khoản; cán bộ không có.
 */
public class MockAccountRepository implements AccountRepository {

    public static final String CUSTOMER_UID = MockAuthRepository.CUSTOMER_UID;
    /** Tài khoản thanh toán chính (hiển thị ở Home). */
    public static final String PRIMARY_ACCOUNT_NUMBER = "334434533433";

    private final List<Account> accounts = Collections.unmodifiableList(Arrays.asList(
            Account.checking(PRIMARY_ACCOUNT_NUMBER, CUSTOMER_UID, "Thanh toán chính", 4_055_000L),
            Account.checking("778812094455", CUSTOMER_UID, "Thanh toán phụ", 1_200_000L),
            Account.saving("556600112233", CUSTOMER_UID, "Tiết kiệm 6 tháng", 50_000_000L,
                    5.2, 6, LocalDate.of(2026, 10, 15)),
            Account.mortgage("990011223344", CUSTOMER_UID, "Vay thế chấp", 850_000_000L,
                    8.5, LocalDate.of(2026, 11, 15), 9_820_000L)));

    @NonNull
    @Override
    public LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid) {
        return MockAsync.run(() -> {
            List<Account> result = new ArrayList<>();
            for (Account account : accounts) {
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
        return MockAsync.run(() -> {
            for (Account account : accounts) {
                if (account.getNumber().equals(accountNumber)) {
                    return Resource.success(account);
                }
            }
            return Resource.error("Không tìm thấy tài khoản.");
        });
    }
}
