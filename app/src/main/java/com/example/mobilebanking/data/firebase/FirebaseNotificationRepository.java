package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thông báo ở users/{uid}/notifications/{id} (B1). Listener giữ sống nên chấm chưa đọc ở Home tự cập nhật khi đánh
 * dấu đã đọc. Chủ nhân chỉ được sửa trường read (Security Rules).
 */
public class FirebaseNotificationRepository implements NotificationRepository {

    private final FirebaseFirestore db;

    public FirebaseNotificationRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    @NonNull
    private CollectionReference collection(@NonNull String ownerUid) {
        return db.collection(FirestoreMappers.USERS).document(ownerUid).collection(FirestoreMappers.NOTIFICATIONS);
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Notification>>> getNotifications(@NonNull String ownerUid) {
        FirestoreQueryLiveData<Notification> source = new FirestoreQueryLiveData<>(collection(ownerUid),
                doc -> doc.getData() == null ? null : FirestoreMappers.notification(doc.getId(), doc.getData()), null);
        return Transformations.map(source, resource -> FirestoreQueryLiveData.map(resource, items -> {
            List<Notification> sorted = new ArrayList<>(items);
            Collections.sort(sorted, (a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
            return sorted;
        }));
    }

    @Override
    public void add(@NonNull String ownerUid, @NonNull Notification notification) {
        FirebaseEnv.await(collection(ownerUid).document(notification.getId())
                .set(FirestoreMappers.notificationDoc(notification)));
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> markAsRead(@NonNull String ownerUid, @NonNull String notificationId) {
        return FirebaseAsync.run(() -> {
            DocumentSnapshot doc = FirebaseEnv.await(collection(ownerUid).document(notificationId).get());
            if (!doc.exists()) {
                return Resource.error("Không tìm thấy thông báo.");
            }
            FirebaseEnv.await(collection(ownerUid).document(notificationId).update("read", true));
            return Resource.success(true);
        });
    }
}
