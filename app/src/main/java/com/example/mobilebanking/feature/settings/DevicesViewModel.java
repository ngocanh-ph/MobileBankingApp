package com.example.mobilebanking.feature.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Background;
import com.example.mobilebanking.domain.model.Device;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.usecase.RemoveDeviceUseCase;

import java.util.List;
import java.util.function.Consumer;

/** Danh sách thiết bị đã đăng nhập; đăng xuất thiết bị khác qua {@link RemoveDeviceUseCase} (có audit). */
public class DevicesViewModel extends ViewModel {

    private final DeviceRepository devices;
    private final RemoveDeviceUseCase removeDevice;
    private final String userId;
    private final MutableLiveData<List<Device>> list = new MutableLiveData<>();

    public DevicesViewModel(@NonNull AuthRepository auth, @NonNull DeviceRepository devices,
                            @NonNull RemoveDeviceUseCase removeDevice) {
        this.devices = devices;
        this.removeDevice = removeDevice;
        User user = auth.getCurrentUser();
        this.userId = user == null ? "" : user.getId();
        refresh();
    }

    /** Đọc thiết bị ở luồng nền (bản Firestore chờ mạng); lỗi mạng thì giữ danh sách đang có. */
    private void refresh() {
        Background.run(() -> devices.getDevices(userId), list::setValue, e -> {
            if (list.getValue() == null) {
                list.setValue(java.util.Collections.emptyList());
            }
        });
    }

    @NonNull
    public LiveData<List<Device>> getDevices() {
        return list;
    }

    /** Xóa thiết bị khác ở luồng nền; kết quả (hoặc null nếu lỗi mạng) trả về luồng chính. */
    public void remove(@NonNull String deviceId, @NonNull Consumer<DeviceRepository.RemoveResult> onDone) {
        Background.run(() -> removeDevice.execute(userId, deviceId), result -> {
            refresh();
            onDone.accept(result);
        }, e -> onDone.accept(null));
    }
}
