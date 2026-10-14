package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.repository.PolicyRepository;

/**
 * Policy mock (policy/main). Ngưỡng sinh trắc 10 triệu/lần và 20 triệu/ngày theo QĐ 2345; bảng phí là SỐ MÔ PHỎNG
 * (nội bộ 0 ₫, liên ngân hàng 1.100 ₫ dưới 10 triệu và 5.500 ₫ từ 10 triệu), xem {@link Policy#simulatedDefault()}.
 */
public class MockPolicyRepository implements PolicyRepository {

    private final Policy policy = Policy.simulatedDefault();

    @NonNull
    @Override
    public LiveData<Resource<Policy>> getPolicy() {
        return MockAsync.run(() -> Resource.success(policy));
    }
}
