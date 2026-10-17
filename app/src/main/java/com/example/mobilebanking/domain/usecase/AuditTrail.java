package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.AuditLog;
import com.example.mobilebanking.domain.repository.AuditLogRepository;

import java.time.Clock;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

/** Ghi audit log cho thao tác của cán bộ: sinh id và thời điểm, dùng chung cho các use case. */
final class AuditTrail {

    private final AuditLogRepository repository;
    private final Clock clock;

    AuditTrail(@NonNull AuditLogRepository repository, @NonNull Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    void record(@NonNull String actorUid, @NonNull AuditAction action, @NonNull String targetId,
                @NonNull Map<String, String> before, @NonNull Map<String, String> after) {
        repository.append(new AuditLog(UUID.randomUUID().toString(), actorUid, action, targetId, before, after,
                clock.instant()));
    }

    void recordCreate(@NonNull String actorUid, @NonNull AuditAction action, @NonNull String targetId,
                      @NonNull Map<String, String> after) {
        record(actorUid, action, targetId, Collections.<String, String>emptyMap(), after);
    }
}
