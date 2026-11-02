package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.Bank;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;

import java.util.List;

public interface BankRepository {

    /** Danh sách ngân hàng nhận tiền (MAV Bank nội bộ và các ngân hàng liên ngân hàng mô phỏng). */
    @NonNull
    LiveData<Resource<List<Bank>>> getBanks();
}
