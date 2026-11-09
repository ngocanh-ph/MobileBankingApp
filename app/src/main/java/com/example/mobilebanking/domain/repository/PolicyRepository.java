package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.system.Policy;

public interface PolicyRepository {

    /** Chính sách hiện hành (policy/main): ngưỡng sinh trắc, hạn mức mặc định, bảng phí. */
    @NonNull
    LiveData<Resource<Policy>> getPolicy();
}
