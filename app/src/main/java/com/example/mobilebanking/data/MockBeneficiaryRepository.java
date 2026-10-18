package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.example.mobilebanking.domain.model.BeneficiaryBook;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Danh bạ mock khớp Figma "Chọn người nhận": Khoa, Hà, Nam, Linh (số tài khoản MAV nội bộ rút về 10 chữ số). Quy tắc
 * thêm, xóa, không trùng nằm ở {@link BeneficiaryBook}; danh bạ này cũng chính là danh bạ ở luồng chuyển tiền. Giữ trong
 * bộ nhớ và phát lại khi đổi. Chỉ khách hàng mock có danh bạ.
 */
public class MockBeneficiaryRepository implements BeneficiaryRepository {

    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z");

    private final MutableLiveData<Resource<List<Beneficiary>>> live = new MutableLiveData<>(Resource.loading());
    private final BeneficiaryBook book = new BeneficiaryBook(Arrays.asList(
            new Beneficiary("b1", "MAV", "1122334455", "Trần Minh Khoa", NOW.minusSeconds(60L * 60 * 24 * 6)),
            new Beneficiary("b2", "VCB", "998877665544", "Lê Thu Hà", NOW.minusSeconds(60L * 60 * 24 * 7)),
            new Beneficiary("b3", "TCB", "01234567890", "Nguyễn Văn Nam", NOW.minusSeconds(60L * 60 * 24 * 9)),
            new Beneficiary("b4", "MB", "556677889900", "Phạm Khánh Linh", NOW.minusSeconds(60L * 60 * 24 * 12))));

    public MockBeneficiaryRepository() {
        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        handler.postDelayed(() -> live.setValue(Resource.success(book.list())), MockAsync.LATENCY_MS);
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Beneficiary>>> getBeneficiaries(@NonNull String ownerUid) {
        if (!MockAuthRepository.CUSTOMER_UID.equals(ownerUid)) {
            return MockAsync.run(() -> Resource.success(new ArrayList<>()));
        }
        return live;
    }

    @NonNull
    @Override
    public LiveData<Resource<Beneficiary>> add(@NonNull String ownerUid, @NonNull String bankCode,
                                               @NonNull String accountNumber, @NonNull String name,
                                               @NonNull String alias) {
        return MockAsync.run(() -> {
            BeneficiaryBook.AddResult result = book.add(bankCode, accountNumber, name, alias, Instant.now());
            if (result == BeneficiaryBook.AddResult.DUPLICATE) {
                return Resource.error("Người nhận đã có trong danh bạ");
            }
            if (result == BeneficiaryBook.AddResult.INVALID) {
                return Resource.error("Thông tin người nhận không hợp lệ");
            }
            live.setValue(Resource.success(book.list()));
            return Resource.success(book.lastAdded());
        });
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> remove(@NonNull String ownerUid, @NonNull String beneficiaryId) {
        return MockAsync.run(() -> {
            if (!book.remove(beneficiaryId)) {
                return Resource.error("Không tìm thấy người nhận");
            }
            live.setValue(Resource.success(book.list()));
            return Resource.success(true);
        });
    }
}
