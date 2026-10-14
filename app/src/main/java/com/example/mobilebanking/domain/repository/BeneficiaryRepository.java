package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Beneficiary;

import java.util.List;

public interface BeneficiaryRepository {

    /**
     * Danh bạ người nhận của người dùng. LiveData sống lâu: thêm người nhận mới thì danh sách được phát lại.
     */
    @NonNull
    LiveData<Resource<List<Beneficiary>>> getBeneficiaries(@NonNull String ownerUid);

    /** Lưu người nhận vào danh bạ. Lỗi nếu cùng ngân hàng và số tài khoản đã có. */
    @NonNull
    LiveData<Resource<Beneficiary>> add(@NonNull String ownerUid, @NonNull String bankCode,
                                        @NonNull String accountNumber, @NonNull String name);
}
