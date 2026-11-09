package com.example.mobilebanking.presentation.feature.officer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.customer.OfficerProfile;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.OfficerProfileRepository;
import com.example.mobilebanking.domain.usecase.customer.OfficerSelfEditUseCase;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.Event;

/** Hồ sơ của cán bộ đang đăng nhập: tải từ users/{uid} và lưu email, địa chỉ (có audit). */
public class OfficerProfileViewModel extends ViewModel {

    private final AuthRepository auth;
    private final OfficerProfileRepository profiles;
    private final OfficerSelfEditUseCase selfEdit;
    private final MutableLiveData<OfficerProfile> profile = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loadFailed = new MutableLiveData<>(false);
    private final MutableLiveData<Event<OfficerSelfEditUseCase.Result>> saveEvents = new MutableLiveData<>();

    public OfficerProfileViewModel(@NonNull AuthRepository auth, @NonNull OfficerProfileRepository profiles,
                                   @NonNull OfficerSelfEditUseCase selfEdit) {
        this.auth = auth;
        this.profiles = profiles;
        this.selfEdit = selfEdit;
    }

    @NonNull
    public LiveData<OfficerProfile> getProfile() {
        return profile;
    }

    @NonNull
    public LiveData<Boolean> getLoadFailed() {
        return loadFailed;
    }

    @NonNull
    public LiveData<Event<OfficerSelfEditUseCase.Result>> getSaveEvents() {
        return saveEvents;
    }

    public void load() {
        User user = auth.getCurrentUser();
        if (user == null) {
            loadFailed.setValue(true);
            return;
        }
        Background.run(() -> profiles.find(user.getId()), found -> {
            if (found == null) {
                loadFailed.setValue(true);
            } else {
                loadFailed.setValue(false);
                profile.setValue(found);
            }
        }, e -> loadFailed.setValue(true));
    }

    /** Lưu email và địa chỉ mới; kết quả (thành công hoặc lỗi) phát một lần qua {@link #getSaveEvents()}. */
    public void save(@NonNull String email, @NonNull String address) {
        User user = auth.getCurrentUser();
        if (user == null) {
            return;
        }
        Background.run(() -> selfEdit.execute(user, email, address), result -> {
            if (result.isSuccess()) {
                profile.setValue(result.getProfile());
            }
            saveEvents.setValue(new Event<>(result));
        }, e -> saveEvents.setValue(new Event<>(new OfficerSelfEditUseCase.Result(null,
                OfficerSelfEditUseCase.Error.SERVICE_UNAVAILABLE))));
    }
}
