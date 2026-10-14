package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Danh bạ mock khớp Figma "Chọn người nhận": Khoa, Hà, Nam, Linh (số tài khoản MAV nội bộ rút về 10 chữ số).
 * Giữ trong bộ nhớ và phát lại khi thêm. Chỉ khách hàng mock có danh bạ.
 */
public class MockBeneficiaryRepository implements BeneficiaryRepository {

    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z");

    private final MutableLiveData<Resource<List<Beneficiary>>> live = new MutableLiveData<>(Resource.loading());
    private final List<Beneficiary> items = new ArrayList<>(Arrays.asList(
            new Beneficiary("b1", "MAV", "1122334455", "Trần Minh Khoa", NOW.minusSeconds(60L * 60 * 24 * 6)),
            new Beneficiary("b2", "VCB", "998877665544", "Lê Thu Hà", NOW.minusSeconds(60L * 60 * 24 * 7)),
            new Beneficiary("b3", "TCB", "01234567890", "Nguyễn Văn Nam", NOW.minusSeconds(60L * 60 * 24 * 9)),
            new Beneficiary("b4", "MB", "556677889900", "Phạm Khánh Linh", NOW.minusSeconds(60L * 60 * 24 * 12))));
    private int nextId = 5;

    public MockBeneficiaryRepository() {
        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        handler.postDelayed(() -> live.setValue(Resource.success(new ArrayList<>(items))), MockAsync.LATENCY_MS);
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
                                               @NonNull String accountNumber, @NonNull String name) {
        return MockAsync.run(() -> {
            for (Beneficiary item : items) {
                if (item.isSameAccount(bankCode, accountNumber)) {
                    return Resource.error("Người nhận đã có trong danh bạ");
                }
            }
            Beneficiary created = new Beneficiary("b" + nextId++, bankCode, accountNumber, name, Instant.now());
            items.add(created);
            live.setValue(Resource.success(new ArrayList<>(items)));
            return Resource.success(created);
        });
    }
}
