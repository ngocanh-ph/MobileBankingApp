package com.example.mobilebanking.feature.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.Device;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.usecase.RemoveDeviceUseCase;

import java.util.List;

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

    private void refresh() {
        list.setValue(devices.getDevices(userId));
    }

    @NonNull
    public LiveData<List<Device>> getDevices() {
        return list;
    }

    @NonNull
    public DeviceRepository.RemoveResult remove(@NonNull String deviceId) {
        DeviceRepository.RemoveResult result = removeDevice.execute(userId, deviceId);
        refresh();
        return result;
    }
}
