package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.AccountLookup;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;

public interface AccountDirectoryRepository {

    /** Thông báo khi không có tài khoản khớp (số lạ). */
    String NOT_FOUND_MESSAGE = "Không tìm thấy tài khoản";

    /**
     * Tra tên chủ tài khoản người nhận. Thành công trả {@link AccountLookup}; số lạ trả lỗi
     * {@link #NOT_FOUND_MESSAGE}. Chỉ tài khoản thanh toán nhận được chuyển tiền.
     */
    @NonNull
    LiveData<Resource<AccountLookup>> lookup(@NonNull String bankCode, @NonNull String accountNumber);
}
