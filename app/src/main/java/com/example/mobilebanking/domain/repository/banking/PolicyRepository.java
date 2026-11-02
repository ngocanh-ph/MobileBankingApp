package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.Policy;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;

public interface PolicyRepository {

    /** Chính sách hiện hành (policy/main): ngưỡng sinh trắc, hạn mức mặc định, bảng phí. */
    @NonNull
    LiveData<Resource<Policy>> getPolicy();
}
