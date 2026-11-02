package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;

import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Ghi audit log cho thao tác của cán bộ: sinh id và thời điểm, dùng chung cho các use case. */
public final class AuditTrail {

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditTrail(@NonNull AuditLogRepository repository, @NonNull Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void record(@NonNull String actorUid, @NonNull AuditAction action, @NonNull String targetId,
                @NonNull Map<String, String> before, @NonNull Map<String, String> after) {
        repository.append(new AuditLog(UUID.randomUUID().toString(), actorUid, action, targetId, before, after,
                clock.instant()));
    }

    /** Ghi một lần nạp tiền tại quầy: số dư trước và sau, mã tham chiếu và id giao dịch. */
    public void recordDeposit(@NonNull String actorUid, @NonNull Transaction deposit) {
        long after = deposit.getToBalanceAfter() == null ? 0 : deposit.getToBalanceAfter();
        Map<String, String> before = new LinkedHashMap<>();
        before.put("balance", Long.toString(after - deposit.getAmount()));
        Map<String, String> result = new LinkedHashMap<>();
        result.put("balance", Long.toString(after));
        result.put("amount", Long.toString(deposit.getAmount()));
        result.put("refCode", deposit.getRefCode() == null ? "" : deposit.getRefCode());
        result.put("txnId", deposit.getTxnId());
        record(actorUid, AuditAction.DEPOSIT, deposit.getAccountNumber(), before, result);
    }

    public void recordCreate(@NonNull String actorUid, @NonNull AuditAction action, @NonNull String targetId,
                      @NonNull Map<String, String> after) {
        record(actorUid, action, targetId, Collections.<String, String>emptyMap(), after);
    }
}
