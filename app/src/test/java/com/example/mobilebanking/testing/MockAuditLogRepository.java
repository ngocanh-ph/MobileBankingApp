package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Audit log mock trong bộ nhớ, mới nhất trước. Có sẵn vài dòng của khách mẫu hôm nay để số liệu "Tổng quan" của
 * cán bộ khớp dữ liệu mẫu (Đỗ Thị Mai đã tạo, eKYC và mở tài khoản; Võ Quốc Bảo mới tạo hồ sơ).
 */
public class MockAuditLogRepository implements AuditLogRepository {

    private final Object lock = new Object();
    private final List<AuditLog> logs = new ArrayList<>();
    private final MutableLiveData<List<AuditLog>> live;

    public MockAuditLogRepository(@NonNull Clock clock) {
        LocalDate today = LocalDate.now(clock.withZone(DateUtils.VIETNAM));
        Map<String, String> none = Collections.emptyMap();
        logs.add(new AuditLog("seed-3", MockCustomerRepository.SEED_OFFICER_UID, AuditAction.CREATE_ACCOUNT,
                MockBankStore.MAI_ACCOUNT_NUMBER, none, map("ownerCif", "0012346", "type", "CHECKING"),
                at(today, 10, 20)));
        logs.add(new AuditLog("seed-2", MockCustomerRepository.SEED_OFFICER_UID, AuditAction.ENROLL_KYC,
                MockCustomerRepository.MAI_UID, map("kycStatus", "NONE"), map("kycStatus", "ENROLLED"),
                at(today, 10, 18)));
        logs.add(new AuditLog("seed-1", MockCustomerRepository.SEED_OFFICER_UID, AuditAction.CREATE_CUSTOMER,
                MockCustomerRepository.MAI_UID, none, map("cif", "0012346", "fullName", "Đỗ Thị Mai"),
                at(today, 10, 15)));
        logs.add(new AuditLog("seed-0", MockCustomerRepository.SEED_OFFICER_UID, AuditAction.CREATE_CUSTOMER,
                MockCustomerRepository.BAO_UID, none, map("cif", "0012347", "fullName", "Võ Quốc Bảo"),
                at(today, 9, 40)));
        live = new MutableLiveData<>(new ArrayList<>(logs));
    }

    private static Instant at(LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(DateUtils.VIETNAM).toInstant();
    }

    private static Map<String, String> map(String... keyValues) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            result.put(keyValues[i], keyValues[i + 1]);
        }
        return result;
    }

    @Override
    public void append(@NonNull AuditLog log) {
        synchronized (lock) {
            logs.add(0, log);
            live.postValue(new ArrayList<>(logs));
        }
    }

    @NonNull
    @Override
    public List<AuditLog> getAll() {
        synchronized (lock) {
            return new ArrayList<>(logs);
        }
    }

    @NonNull
    @Override
    public LiveData<List<AuditLog>> logsLive() {
        return live;
    }
}
