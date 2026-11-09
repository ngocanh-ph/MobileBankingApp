package com.example.mobilebanking.presentation.feature.face;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.usecase.face.SelfEnrollFaceUseCase;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.Event;

/**
 * Trạng thái và thao tác lưu khi khách tự đăng ký khuôn mặt. Chỉ phục vụ khách đang đăng nhập (uid lấy từ phiên).
 */
public class FaceEnrollViewModel extends ViewModel {

    private final AuthRepository auth;
    private final SelfEnrollFaceUseCase useCase;
    private final MutableLiveData<SelfEnrollFaceUseCase.Status> status = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Boolean>> enrollEvents = new MutableLiveData<>();

    public FaceEnrollViewModel(@NonNull AuthRepository auth, @NonNull SelfEnrollFaceUseCase useCase) {
        this.auth = auth;
        this.useCase = useCase;
    }

    /** null khi chưa tải xong. */
    @NonNull
    public LiveData<SelfEnrollFaceUseCase.Status> getStatus() {
        return status;
    }

    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** true khi lưu thành công, false khi lưu lỗi hoặc quyền đã đóng. */
    @NonNull
    public LiveData<Event<Boolean>> getEnrollEvents() {
        return enrollEvents;
    }

    /** Đọc lại hồ sơ khuôn mặt của khách đang đăng nhập. */
    public void refresh() {
        User user = auth.getCurrentUser();
        if (user == null) {
            status.setValue(SelfEnrollFaceUseCase.Status.UNAVAILABLE);
            return;
        }
        Background.run(() -> useCase.status(user.getId()), status::setValue,
                e -> status.setValue(SelfEnrollFaceUseCase.Status.UNAVAILABLE));
    }

    /** Lưu khuôn mặt vừa quét (đúng một lần cho mỗi lần cán bộ mở quyền). */
    public void enroll(@NonNull FaceCapture face) {
        User user = auth.getCurrentUser();
        if (user == null || Boolean.TRUE.equals(saving.getValue())) {
            return;
        }
        saving.setValue(true);
        Background.run(() -> useCase.enroll(user.getId(), face), ok -> {
            saving.setValue(false);
            enrollEvents.setValue(new Event<>(ok));
        }, e -> {
            saving.setValue(false);
            enrollEvents.setValue(new Event<>(false));
        });
    }
}
