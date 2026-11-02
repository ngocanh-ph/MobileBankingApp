package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Bank;
import com.example.mobilebanking.domain.repository.banking.BankRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Danh sách ngân hàng mô phỏng khớp Figma "Chọn ngân hàng" (không kết nối ngân hàng thật). */
public class MockBankRepository implements BankRepository {

    /** Danh sách dùng chung với seed Firebase (banks/{mã}) để hai chế độ có cùng ngân hàng. */
    public static final List<Bank> BANKS = Collections.unmodifiableList(Arrays.asList(
            new Bank("MAV", "MAV Bank", "Ngân hàng số MAV", true),
            new Bank("VCB", "Vietcombank", "NHTMCP Ngoại thương VN", true),
            new Bank("VNPAY", "VNPay", "Cổng thanh toán VNPAY", true),
            new Bank("BIDV", "BIDV", "NH Đầu tư và Phát triển VN", true),
            new Bank("AGB", "Agribank", "NH Nông nghiệp và PTNT", true),
            new Bank("CTG", "Vietinbank", "NHTMCP Công Thương VN", true),
            new Bank("MB", "MB", "NHTMCP Quân Đội", true),
            new Bank("TCB", "Techcombank", "NHTMCP Kỹ Thương VN", true)));

    private final List<Bank> banks = BANKS;

    @NonNull
    @Override
    public LiveData<Resource<List<Bank>>> getBanks() {
        return MockAsync.run(() -> Resource.success(banks));
    }
}
