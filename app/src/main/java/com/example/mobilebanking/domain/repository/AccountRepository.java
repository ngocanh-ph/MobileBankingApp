package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;

import java.util.List;

public interface AccountRepository {

    /** Mọi tài khoản của chủ sở hữu, theo thứ tự hiển thị (thanh toán, tiết kiệm, vay). */
    @NonNull
    LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid);

    @NonNull
    LiveData<Resource<Account>> getAccount(@NonNull String accountNumber);
}
