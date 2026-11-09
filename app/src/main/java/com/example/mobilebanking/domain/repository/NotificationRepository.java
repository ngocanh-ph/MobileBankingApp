package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.system.Notification;

import java.util.List;

public interface NotificationRepository {

    /**
     * Danh sách thông báo của người dùng, mới nhất trước. LiveData sống lâu: mọi thay đổi
     * (ví dụ đánh dấu đã đọc) được phát lại, nên số chưa đọc ở Home cập nhật theo.
     */
    @NonNull
    LiveData<Resource<List<Notification>>> getNotifications(@NonNull String ownerUid);

    /** Tạo thông báo cho {@code ownerUid} (ví dụ cán bộ báo khách đã được mở quyền đăng ký khuôn mặt). Có thể ném lỗi mạng. */
    void add(@NonNull String ownerUid, @NonNull Notification notification);

    /** Đánh dấu một thông báo đã đọc. */
    @NonNull
    LiveData<Resource<Boolean>> markAsRead(@NonNull String ownerUid, @NonNull String notificationId);
}
