package com.example.mobilebanking.domain.model.officer;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Một dòng nhật ký thao tác của cán bộ. Bất biến và chỉ thêm, không sửa (Security and Data Model, B7).
 * {@code before}/{@code after} là ảnh chụp các trường bị ảnh hưởng, không chứa dữ liệu nhạy cảm như mật khẩu hay CCCD.
 */
public final class AuditLog {

    private final String id;
    private final String actorUid;
    private final AuditAction action;
    private final String targetId;
    private final Map<String, String> before;
    private final Map<String, String> after;
    private final Instant at;

    public AuditLog(@NonNull String id, @NonNull String actorUid, @NonNull AuditAction action,
                    @NonNull String targetId, @NonNull Map<String, String> before,
                    @NonNull Map<String, String> after, @NonNull Instant at) {
        this.id = id;
        this.actorUid = actorUid;
        this.action = action;
        this.targetId = targetId;
        this.before = Collections.unmodifiableMap(new LinkedHashMap<>(before));
        this.after = Collections.unmodifiableMap(new LinkedHashMap<>(after));
        this.at = at;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getActorUid() {
        return actorUid;
    }

    @NonNull
    public AuditAction getAction() {
        return action;
    }

    /** Đối tượng bị tác động: uid khách hàng, số tài khoản hoặc mã kỳ hạn lãi suất. */
    @NonNull
    public String getTargetId() {
        return targetId;
    }

    @NonNull
    public Map<String, String> getBefore() {
        return before;
    }

    @NonNull
    public Map<String, String> getAfter() {
        return after;
    }

    @NonNull
    public Instant getAt() {
        return at;
    }
}
