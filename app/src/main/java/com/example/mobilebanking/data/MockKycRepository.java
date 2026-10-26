package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.KycRecord;
import com.example.mobilebanking.domain.repository.KycRepository;

import java.util.HashMap;
import java.util.Map;

/**
 * Hồ sơ khuôn mặt trong bộ nhớ (USE_FIREBASE=false). Khởi đầu RỖNG: khách mock chưa có khuôn mặt cho tới khi cán bộ
 * đăng ký ở màn "Đăng ký lại khuôn mặt"; mất khi tắt app.
 */
public class MockKycRepository implements KycRepository {

    private final Map<String, KycRecord> records = new HashMap<>();

    @Nullable
    @Override
    public synchronized KycRecord find(@NonNull String uid) {
        return records.get(uid);
    }

    @Override
    public synchronized void save(@NonNull KycRecord record) {
        records.put(record.getUid(), record);
    }
}
