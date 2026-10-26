package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.LockoutPolicy;

import java.util.HashMap;
import java.util.Map;

/**
 * Bộ nhớ đệm bộ đếm sai của {@link FirestoreAuthLockRepository}. Việc đọc server chạy ngầm và có thể về SAU khi máy đã ghi
 * lần sai mới; nếu cứ nhận thì bộ đếm cũ ghi đè bộ đếm mới và PIN sai không bao giờ tích đủ ngưỡng khóa. Vì vậy một kết quả
 * đọc chỉ được nhận khi không có lần ghi nào xảy ra hoặc đang chờ kể từ lúc nó được gửi đi.
 *
 * <p>Cùng lỗi đó còn xảy ra khi lệnh ghi THẤT BẠI (Rules từ chối, mất quyền, doc thiếu field): server giữ số cũ thấp hơn, lần
 * đọc sau trả số cũ và xóa sạch bộ đếm cục bộ nên không bao giờ khóa. Sau một lần ghi thất bại, bộ đếm của máy ({@code
 * diverged}) thắng mọi kết quả đọc thấp hơn nó cho tới khi một lần ghi thành công đưa server theo kịp. Thuần Java để test
 * bằng JUnit.
 */
final class AuthLockCache {

    private static final class Entry {
        LockoutPolicy.State state;
        long writes;
        int inFlight;
        boolean diverged;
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
        return entry == null ? null : entry.state;
    }

    /** Gọi ngay trước khi gửi lệnh đọc; giữ lại số hiệu trả về để đưa vào {@link #applyRead}. */
    synchronized long beginRead(@NonNull String userId) {
        return entry(userId).writes;
    }

    /** Nhận kết quả đọc nếu không có lần ghi nào từ lúc gửi lệnh đọc và không còn lần ghi nào đang chờ. */
    synchronized boolean applyRead(@NonNull String userId, long ticket, @NonNull LockoutPolicy.State fromServer) {
        Entry entry = entry(userId);
        if (entry.writes != ticket || entry.inFlight > 0) {
            return false;
        }
        if (entry.diverged && entry.state != null) {
            if (!isBehind(fromServer, entry.state)) {
                entry.diverged = false; // server đã theo kịp (hoặc cán bộ đặt cao hơn): tin server trở lại
                entry.state = fromServer;
                return true;
            }
            return false;
        }
        entry.state = fromServer;
        return true;
    }

    /** Server thấp hơn máy về số lần sai hoặc hết khóa sớm hơn: dấu hiệu lệnh ghi của máy không đến được server. */
    private static boolean isBehind(LockoutPolicy.State server, LockoutPolicy.State local) {
        if (server.getFailedCount() < local.getFailedCount()) {
            return true;
        }
        return local.getLockedUntil() != null
                && (server.getLockedUntil() == null || server.getLockedUntil().isBefore(local.getLockedUntil()));
    }

    /** Lần ghi gần nhất thất bại và server chưa theo kịp: bộ đếm của máy đang đi trước server. */
    synchronized boolean isDiverged(@NonNull String userId) {
        Entry entry = entries.get(userId);
        return entry != null && entry.diverged;
    }

    /** Máy vừa ghi trạng thái mới: giữ ngay trong bộ nhớ đệm và coi mọi lần đọc đã gửi trước đó là cũ. */
    synchronized void beginWrite(@NonNull String userId, @NonNull LockoutPolicy.State state) {
        Entry entry = entry(userId);
        entry.state = state;
        entry.writes++;
        entry.inFlight++;
    }

    /** Lệnh ghi đã xong. Thất bại thì máy đi trước server (diverged); thành công thì server đã bằng máy. */
    synchronized void endWrite(@NonNull String userId, boolean success) {
        Entry entry = entry(userId);
        if (entry.inFlight > 0) {
            entry.inFlight--;
        }
        entry.diverged = !success;
    }
}
