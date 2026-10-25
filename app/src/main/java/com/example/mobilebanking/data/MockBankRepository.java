package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.repository.BankRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Danh sách ngân hàng mô phỏng khớp Figma "Chọn ngân hàng" (không kết nối ngân hàng thật). */
public class MockBankRepository implements BankRepository {

    /** Danh sách dùng chung với seed Firebase (banks/{mã}) để hai chế độ có cùng ngân hàng. */
    public static final List<Bank> BANKS = Collections.unmodifiableList(Arrays.asList(
            new Bank("MAV", "MAV Bank", true),
            new Bank("VCB", "Vietcombank", true),
            new Bank("CTG", "VietinBank", true),
            new Bank("BIDV", "BIDV", true),
            new Bank("TCB", "Techcombank", true),
            new Bank("MB", "MB Bank", true),
            new Bank("ACB", "ACB", true),
            new Bank("TPB", "TPBank", true),
            new Bank("VPB", "VPBank", true)));

    private final List<Bank> banks = BANKS;

    @NonNull
    @Override
    public LiveData<Resource<List<Bank>>> getBanks() {
        return MockAsync.run(() -> Resource.success(banks));
    }
}
