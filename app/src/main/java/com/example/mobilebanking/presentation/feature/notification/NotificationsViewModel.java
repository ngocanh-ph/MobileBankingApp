package com.example.mobilebanking.presentation.feature.notification;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;

import java.util.List;

/** Danh sách thông báo của khách (trừ tiền, nhận tiền, nhắc nợ...), mới nhất trước; đánh dấu đã đọc khi bấm vào. */
public class NotificationsViewModel extends ViewModel {

    private final NotificationRepository repository;
    private final String uid;
    private final LiveData<Resource<List<Notification>>> notifications;

    public NotificationsViewModel(@NonNull AuthRepository auth, @NonNull NotificationRepository repository) {
        this.repository = repository;
        User user = auth.getCurrentUser();
        uid = user == null ? null : user.getId();
        MutableLiveData<String> owner = new MutableLiveData<>();
        if (uid != null) {
            owner.setValue(uid);
        }
        notifications = Transformations.switchMap(owner, repository::getNotifications);
    }

    @NonNull
    public LiveData<Resource<List<Notification>>> getNotifications() {
        return notifications;
    }

    /** Đánh dấu một thông báo đã đọc; danh sách tự cập nhật qua LiveData sống lâu của repository. */
    public void markAsRead(@NonNull Notification notification) {
        if (uid == null || notification.isRead()) {
            return;
        }
        LiveData<Resource<Boolean>> result = repository.markAsRead(uid, notification.getId());
        result.observeForever(new androidx.lifecycle.Observer<Resource<Boolean>>() {
            @Override
            public void onChanged(Resource<Boolean> resource) {
                if (resource.status != Resource.Status.LOADING) {
                    result.removeObserver(this);
                }
            }
        });
    }
}
