package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Bank;

import java.util.List;

public interface BankRepository {

    /** Danh sách ngân hàng nhận tiền (MAV Bank nội bộ và các ngân hàng liên ngân hàng mô phỏng). */
    @NonNull
    LiveData<Resource<List<Bank>>> getBanks();
}
