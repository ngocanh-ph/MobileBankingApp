package com.example.mobilebanking.feature.notification;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Notification;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;

import java.util.ArrayList;
import java.util.List;

/** Danh sách thông báo có bộ lọc (Tất cả, Giao dịch, Bảo mật); bấm một thông báo thì đánh dấu đã đọc. */
public class NotificationViewModel extends ViewModel {

    public enum Filter { ALL, TRANSACTIONS, SECURITY }

    private final NotificationRepository repository;
    private final String ownerUid;
    private final LiveData<Resource<List<Notification>>> notifications;
    private final MutableLiveData<Filter> filter = new MutableLiveData<>(Filter.ALL);
    private final MediatorLiveData<List<Notification>> visibleNotifications = new MediatorLiveData<>();
    private final MediatorLiveData<Event<Resource<Boolean>>> markReadEvents = new MediatorLiveData<>();

    public NotificationViewModel(@NonNull AuthRepository auth, @NonNull NotificationRepository repository) {
        this.repository = repository;
        User user = auth.getCurrentUser();
        this.ownerUid = user == null ? "" : user.getId();
        MutableLiveData<String> uid = new MutableLiveData<>(ownerUid);
        notifications = Transformations.switchMap(uid, repository::getNotifications);
        visibleNotifications.addSource(notifications, resource -> recompute());
        visibleNotifications.addSource(filter, f -> recompute());
    }

    private void recompute() {
        Resource<List<Notification>> resource = notifications.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        Filter current = filter.getValue() == null ? Filter.ALL : filter.getValue();
        List<Notification> result = new ArrayList<>();
        for (Notification notification : resource.data) {
            if (matches(current, notification.getType())) {
                result.add(notification);
            }
        }
        visibleNotifications.setValue(result);
    }

    private static boolean matches(Filter filter, Notification.Type type) {
        switch (filter) {
            case TRANSACTIONS:
                return type == Notification.Type.TRANSFER_RECEIVED || type == Notification.Type.TRANSFER_SENT
                        || type == Notification.Type.PAYMENT_SENT || type == Notification.Type.DEPOSIT_RECEIVED;
            case SECURITY:
                return type == Notification.Type.SECURITY_ALERT || type == Notification.Type.ACCOUNT_LOCKED;
            default:
                return true;
        }
    }

    public LiveData<Resource<List<Notification>>> getNotifications() {
        return notifications;
    }

    /** Danh sách đã lọc; chỉ phát khi tải xong. */
    public LiveData<List<Notification>> getVisibleNotifications() {
        return visibleNotifications;
    }

    public void setFilter(@NonNull Filter newFilter) {
        filter.setValue(newFilter);
    }

    @NonNull
    public Filter getFilter() {
        Filter current = filter.getValue();
        return current == null ? Filter.ALL : current;
    }

    /** Kết quả đánh dấu đã đọc (chỉ cần quan tâm khi lỗi); danh sách tự cập nhật qua repository. */
    public LiveData<Event<Resource<Boolean>>> getMarkReadEvents() {
        return markReadEvents;
    }

    public void markAsRead(@NonNull Notification notification) {
        if (notification.isRead()) {
            return;
        }
        LiveData<Resource<Boolean>> source = repository.markAsRead(ownerUid, notification.getId());
        markReadEvents.addSource(source, resource -> {
            if (resource.status != Resource.Status.LOADING) {
                markReadEvents.removeSource(source);
                markReadEvents.setValue(new Event<>(resource));
            }
        });
    }
}
