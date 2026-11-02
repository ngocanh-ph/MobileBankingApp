package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * LiveData của một truy vấn Firestore: gắn snapshot listener khi có observer đầu tiên và gỡ khi không còn, nên không
 * đọc thừa trên gói Spark (Architecture mục 8, điểm 7). Document hỏng (mapper trả null) bị bỏ qua.
 */
public final class FirestoreQueryLiveData<T> extends LiveData<Resource<List<T>>> {

    public interface Mapper<T> {
        /** Chuyển document thành model, null nếu document hỏng. */
        @Nullable
    public     T map(@NonNull DocumentSnapshot document);
    }

    private final Query query;
    private final Mapper<T> mapper;
    private final Consumer<List<T>> onData;
    private ListenerRegistration registration;

    public FirestoreQueryLiveData(@NonNull Query query, @NonNull Mapper<T> mapper, @Nullable Consumer<List<T>> onData) {
        super(Resource.<List<T>>loading());
        this.query = query;
        this.mapper = mapper;
        this.onData = onData;
    }

    @Override
    protected void onActive() {
        registration = query.addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null) {
                setValue(Resource.<List<T>>error(messageOf(error)));
                return;
            }
            List<T> items = new ArrayList<>();
            for (DocumentSnapshot document : snapshot.getDocuments()) {
                T item = mapper.map(document);
                if (item != null) {
                    items.add(item);
                }
            }
            if (onData != null) {
                onData.accept(items);
            }
            setValue(Resource.success(items));
        });
    }

    @Override
    protected void onInactive() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }

    /** Biến đổi dữ liệu của một Resource, giữ nguyên trạng thái LOADING và ERROR. */
    @NonNull
    public static <A, B> Resource<B> map(@NonNull Resource<A> source, @NonNull Function<A, B> transform) {
        switch (source.status) {
            case SUCCESS:
                return Resource.success(transform.apply(source.data));
            case ERROR:
                return Resource.error(source.message == null ? "" : source.message);
            default:
                return Resource.loading();
        }
    }

    @NonNull
    static String messageOf(@Nullable Exception error) {
        if (error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return "Bạn không có quyền xem dữ liệu này.";
        }
        return "Không tải được dữ liệu. Kiểm tra kết nối và thử lại.";
    }
}
