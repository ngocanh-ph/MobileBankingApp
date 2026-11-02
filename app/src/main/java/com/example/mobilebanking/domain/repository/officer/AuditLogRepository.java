package com.example.mobilebanking.domain.repository.officer;

import com.example.mobilebanking.domain.model.officer.AuditLog;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import java.util.List;

/** Nhật ký thao tác của cán bộ (auditLogs): chỉ thêm, không sửa, không xóa (Security and Data Model, B7). */
public interface AuditLogRepository {

    void append(@NonNull AuditLog log);

    /** Toàn bộ nhật ký, mới nhất trước. */
    @NonNull
    List<AuditLog> getAll();

    /** Nhật ký phát lại mỗi khi có dòng mới, mới nhất trước. */
    @NonNull
    LiveData<List<AuditLog>> logsLive();
}
