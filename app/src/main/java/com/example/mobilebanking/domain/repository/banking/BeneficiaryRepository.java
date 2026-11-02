package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.Beneficiary;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;

import java.util.List;

public interface BeneficiaryRepository {

    /**
     * Danh bạ người nhận của người dùng. LiveData sống lâu: thêm người nhận mới thì danh sách được phát lại.
     */
    @NonNull
    LiveData<Resource<List<Beneficiary>>> getBeneficiaries(@NonNull String ownerUid);

    /** Lưu người nhận vào danh bạ. Lỗi nếu cùng ngân hàng và số tài khoản đã có. */
    @NonNull
    default LiveData<Resource<Beneficiary>> add(@NonNull String ownerUid, @NonNull String bankCode,
                                                @NonNull String accountNumber, @NonNull String name) {
        return add(ownerUid, bankCode, accountNumber, name, "");
    }

    /** Như trên, kèm tên gợi nhớ (không bắt buộc). {@code name} phải là tên chủ tài khoản do tra cứu trả về. */
    @NonNull
    LiveData<Resource<Beneficiary>> add(@NonNull String ownerUid, @NonNull String bankCode,
                                        @NonNull String accountNumber, @NonNull String name, @NonNull String alias);

    /** Xóa người nhận khỏi danh bạ; danh sách được phát lại. */
    @NonNull
    LiveData<Resource<Boolean>> remove(@NonNull String ownerUid, @NonNull String beneficiaryId);
}
