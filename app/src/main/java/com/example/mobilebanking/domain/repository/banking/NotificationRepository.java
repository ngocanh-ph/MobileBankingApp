package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.Notification;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;

import java.util.List;

public interface NotificationRepository {

    /**
     * Danh sách thông báo của người dùng, mới nhất trước. LiveData sống lâu: mọi thay đổi
     * (ví dụ đánh dấu đã đọc) được phát lại, nên số chưa đọc ở Home cập nhật theo.
     */
    @NonNull
    LiveData<Resource<List<Notification>>> getNotifications(@NonNull String ownerUid);

    /** Đánh dấu một thông báo đã đọc. */
    @NonNull
    LiveData<Resource<Boolean>> markAsRead(@NonNull String ownerUid, @NonNull String notificationId);
}
