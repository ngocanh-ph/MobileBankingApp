package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountStatus;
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
    public static final String PRIMARY_ACCOUNT_NUMBER = "3344345334";
    /** Tài khoản thanh toán thứ ba (số dư 150 triệu) dùng để thử chuyển khoản lớn. */
    public static final String THIRD_CHECKING_NUMBER = "5588776611";

    private final List<Account> accounts = Collections.unmodifiableList(Arrays.asList(
            // Hạn mức do khách tự đặt thấp hơn mặc định của policy: 50 triệu/giao dịch, 100 triệu/ngày
            Account.checking(PRIMARY_ACCOUNT_NUMBER, CUSTOMER_UID, "Thanh toán chính", 4_055_000L,
                    AccountStatus.ACTIVE, 50_000_000L, 100_000_000L, 0L, null),
            Account.checking("7788120944", CUSTOMER_UID, "Thanh toán phụ", 1_200_000L),
            // Tài khoản đủ tiền để thử luồng chuyển tiền lớn (sinh trắc học): hạn mức mặc định 500 triệu/1 tỷ
            Account.checking(THIRD_CHECKING_NUMBER, CUSTOMER_UID, "Thanh toán dự phòng", 150_000_000L),
            Account.saving("5566001122", CUSTOMER_UID, "Tiết kiệm 6 tháng", 50_000_000L,
                    5.2, 6, LocalDate.of(2026, 10, 15)),
            Account.mortgage("9900112233", CUSTOMER_UID, "Vay thế chấp", 850_000_000L,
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
