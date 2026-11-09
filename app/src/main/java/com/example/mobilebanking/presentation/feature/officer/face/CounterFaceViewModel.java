package com.example.mobilebanking.presentation.feature.officer.face;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.usecase.face.EnrollFaceAtCounterUseCase;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.Event;

/** Lưu khuôn mặt cán bộ quét hộ khách tại quầy (sau khi khách đồng ý); kết quả null là thành công. */
public class CounterFaceViewModel extends ViewModel {

    /** Kết quả một lần lưu: {@code error == null} nghĩa là đã lưu. */
    public static final class Outcome {
        @Nullable
        public final EnrollFaceAtCounterUseCase.Error error;

        Outcome(@Nullable EnrollFaceAtCounterUseCase.Error error) {
            this.error = error;
        }
    }

    private final AuthRepository auth;
    private final EnrollFaceAtCounterUseCase useCase;
    private final MutableLiveData<Event<Outcome>> outcomes = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);

    public CounterFaceViewModel(@NonNull AuthRepository auth, @NonNull EnrollFaceAtCounterUseCase useCase) {
        this.auth = auth;
        this.useCase = useCase;
    }

    @NonNull
    public LiveData<Event<Outcome>> getOutcomes() {
        return outcomes;
    }

    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    public void enroll(@NonNull String customerUid, @NonNull FaceCapture face, boolean consented) {
        User officer = auth.getCurrentUser();
        if (officer == null || Boolean.TRUE.equals(saving.getValue())) {
            return;
        }
        saving.setValue(true);
        Background.run(() -> useCase.enroll(officer, customerUid, face, consented), error -> {
            saving.setValue(false);
            outcomes.setValue(new Event<>(new Outcome(error)));
        }, e -> {
            saving.setValue(false);
            outcomes.setValue(new Event<>(new Outcome(EnrollFaceAtCounterUseCase.Error.SERVICE_UNAVAILABLE)));
        });
    }
}
