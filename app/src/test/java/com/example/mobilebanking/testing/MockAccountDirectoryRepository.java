package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.AccountLookup;
import com.example.mobilebanking.domain.repository.banking.AccountDirectoryRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Tra tên chủ tài khoản từ dữ liệu mock (mô phỏng Napas): các tài khoản của khách mock, người nhận trong danh bạ
 * và số mẫu trong Figma. Số lạ trả "Không tìm thấy tài khoản". Tài khoản tiết kiệm/vay không nhận tiền nên không có ở đây.
 */
public class MockAccountDirectoryRepository implements AccountDirectoryRepository {

    /** Danh sách dùng chung với seed Firebase (accountDirectory/{số}) để hai chế độ tra ra cùng tên. */
    public static final List<AccountLookup> ENTRIES = Collections.unmodifiableList(Arrays.asList(
            // MAV Bank (nội bộ, 10 chữ số)
            new AccountLookup("MAV", "1122334455", "TRAN MINH KHOA"),
            new AccountLookup("MAV", MockAccountRepository.PRIMARY_ACCOUNT_NUMBER, "PHAM NGOC ANH"),
            new AccountLookup("MAV", "7788120944", "PHAM NGOC ANH"),
            new AccountLookup("MAV", MockAccountRepository.THIRD_CHECKING_NUMBER, "PHAM NGOC ANH"),
            // Ngân hàng khác (8 đến 16 chữ số)
            new AccountLookup("VCB", "998877665544", "LE THU HA"),
            new AccountLookup("VCB", "007100123456", "TRAN THI BINH"),
            new AccountLookup("TCB", "01234567890", "NGUYEN VAN NAM"),
            new AccountLookup("MB", "556677889900", "PHAM KHANH LINH")));

    private final List<AccountLookup> entries = ENTRIES;

    @NonNull
    @Override
    public LiveData<Resource<AccountLookup>> lookup(@NonNull String bankCode, @NonNull String accountNumber) {
        return MockAsync.run(() -> {
            for (AccountLookup entry : entries) {
                if (entry.getBankCode().equals(bankCode) && entry.getAccountNumber().equals(accountNumber)) {
                    return Resource.success(entry);
                }
            }
            return Resource.error(NOT_FOUND_MESSAGE);
        });
    }
}
