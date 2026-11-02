package com.example.mobilebanking.core.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.function.Consumer;

/** LiveData của một document Firestore (snapshot listener gắn theo vòng đời observer). */
public final class FirestoreDocLiveData<T> extends LiveData<Resource<T>> {

    public interface Mapper<T> {
        /** Chuyển dữ liệu document thành model; null nếu document không tồn tại hoặc hỏng. */
        @Nullable
        T map(@NonNull String id, @Nullable java.util.Map<String, Object> data);
    }

    private final DocumentReference reference;
    private final Mapper<T> mapper;
    private final String notFoundMessage;
    private final Consumer<T> onData;
    private ListenerRegistration registration;

    public FirestoreDocLiveData(@NonNull DocumentReference reference, @NonNull Mapper<T> mapper,
                         @NonNull String notFoundMessage, @Nullable Consumer<T> onData) {
        super(Resource.<T>loading());
        this.reference = reference;
        this.mapper = mapper;
        this.notFoundMessage = notFoundMessage;
        this.onData = onData;
    }

    @Override
    protected void onActive() {
        registration = reference.addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null) {
                setValue(Resource.<T>error(FirestoreQueryLiveData.messageOf(error)));
                return;
            }
            T item = snapshot.exists() ? mapper.map(snapshot.getId(), snapshot.getData()) : null;
            if (item == null) {
                setValue(Resource.<T>error(notFoundMessage));
                return;
            }
            if (onData != null) {
                onData.accept(item);
            }
            setValue(Resource.success(item));
        });
    }

    @Override
    protected void onInactive() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }
}
