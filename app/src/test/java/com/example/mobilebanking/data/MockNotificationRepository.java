package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.repository.NotificationRepository;

import java.util.List;

/**
 * Thông báo mock lấy từ {@link MockBankStore}: thông báo tạo sau khi chuyển tiền tự hiện ở màn Thông báo và chấm
 * chưa đọc ở Home. Dữ liệu ban đầu khớp Figma (2 chưa đọc, 3 đã đọc).
 */
public class MockNotificationRepository implements NotificationRepository {

    private final MockBankStore store;

    public MockNotificationRepository(@NonNull MockBankStore store) {
        this.store = store;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Notification>>> getNotifications(@NonNull String ownerUid) {
        return Transformations.map(store.notificationsLive(ownerUid), Resource::success);
    }

    @Override
    public void add(@NonNull String ownerUid, @NonNull Notification notification) {
        store.addNotification(ownerUid, notification);
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> markAsRead(@NonNull String ownerUid, @NonNull String notificationId) {
        return MockAsync.run(() -> store.markNotificationRead(ownerUid, notificationId)
                ? Resource.success(true)
                : Resource.error("Không tìm thấy thông báo."));
    }
}
