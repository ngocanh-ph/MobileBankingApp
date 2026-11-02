package com.example.mobilebanking.data.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.identity.LockoutPolicy;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Bộ nhớ đệm của {@link FirestoreAuthLockRepository}: góc nhìn về server (bộ đếm, lockedUntil, unlockedAt) và số đếm server
 * đã được xác nhận để phát lại các lần ghi theo từng bước +1. Việc đọc server chạy ngầm và có thể về SAU khi máy đã ghi lần
 * sai mới, nên một kết quả đọc chỉ được nhận vào "góc nhìn" khi không có lần ghi nào xảy ra hoặc đang chờ kể từ lúc nó được
 * gửi đi. Đây chỉ là ĐỀ XUẤT từ server: quyết định cuối cùng (không bao giờ hạ bộ đếm cục bộ) nằm ở SmartOtpManager. Thuần
 * Java để test bằng JUnit.
 */
final class AuthLockCache {

    private static final class Entry {
        LockoutPolicy.State view;
        LockoutPolicy.State confirmed;
        Instant unlockedAt;
        long writes;
        int inFlight;
    }

    private final Map<String, Entry> entries = new HashMap<>();

    private Entry entry(String userId) {
        Entry entry = entries.get(userId);
        if (entry == null) {
            entry = new Entry();
            entries.put(userId, entry);
        }
        return entry;
    }

    @Nullable
    synchronized LockoutPolicy.State get(@NonNull String userId) {
        Entry entry = entries.get(userId);
        return entry == null ? null : entry.view;
    }

    /** Thời điểm cán bộ mở khóa lớn nhất đã thấy trên server (luôn nhận, vì giá trị cũ hơn không gây hại). */
    @Nullable
    synchronized Instant getUnlockedAt(@NonNull String userId) {
        Entry entry = entries.get(userId);
        return entry == null ? null : entry.unlockedAt;
    }

    /** Trạng thái server đã xác nhận (đọc về hoặc ghi thành công); null nếu chưa biết. */
    @Nullable
    synchronized LockoutPolicy.State confirmed(@NonNull String userId) {
        Entry entry = entries.get(userId);
        return entry == null ? null : entry.confirmed;
    }

    synchronized void setConfirmed(@NonNull String userId, @NonNull LockoutPolicy.State state) {
        entry(userId).confirmed = state;
    }

    /** Gọi ngay trước khi gửi lệnh đọc; giữ lại số hiệu trả về để đưa vào {@link #applyRead}. */
    synchronized long beginRead(@NonNull String userId) {
        return entry(userId).writes;
    }

    /** Nhận kết quả đọc nếu không có lần ghi nào từ lúc gửi lệnh đọc và không còn lần ghi nào đang chờ. */
    synchronized boolean applyRead(@NonNull String userId, long ticket, @NonNull LockoutPolicy.State fromServer,
                                   @Nullable Instant unlockedAt) {
        Entry entry = entry(userId);
        if (unlockedAt != null && (entry.unlockedAt == null || unlockedAt.isAfter(entry.unlockedAt))) {
            entry.unlockedAt = unlockedAt;
        }
        if (entry.writes != ticket || entry.inFlight > 0) {
            return false;
        }
        entry.view = fromServer;
        entry.confirmed = fromServer;
        return true;
    }

    /** Máy vừa ghi trạng thái mới: giữ ngay trong bộ nhớ đệm và coi mọi lần đọc đã gửi trước đó là cũ. */
    synchronized void beginWrite(@NonNull String userId, @NonNull LockoutPolicy.State state) {
        Entry entry = entry(userId);
        entry.view = state;
        entry.writes++;
        entry.inFlight++;
    }

    /** Một yêu cầu ghi đã xong (thành công hay thất bại). */
    synchronized void endWrite(@NonNull String userId) {
        Entry entry = entry(userId);
        if (entry.inFlight > 0) {
            entry.inFlight--;
        }
    }
}
