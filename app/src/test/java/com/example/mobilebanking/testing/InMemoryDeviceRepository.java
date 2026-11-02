package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.identity.Device;
import com.example.mobilebanking.domain.repository.identity.DeviceRepository;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Thiết bị đã đăng nhập (mock trong bộ nhớ, thuần Java). Thiết bị hiện tại luôn có, hiện "vừa xong" và không xóa được.
 * Các thiết bị khác do {@link #seed} thêm; xóa thì không còn tin cậy cho tới khi {@link #trust} lại.
 */
public class InMemoryDeviceRepository implements DeviceRepository {

    private final String currentId;
    private final String currentName;
    private final String currentLocation;
    private final Clock clock;
    private final Map<String, List<Device>> others = new HashMap<>();

    public InMemoryDeviceRepository(@NonNull String currentId, @NonNull String currentName,
                                    @NonNull String currentLocation, @NonNull Clock clock) {
        this.currentId = currentId;
        this.currentName = currentName;
        this.currentLocation = currentLocation;
        this.clock = clock;
    }

    /** Thêm một thiết bị khác đã đăng nhập trước đó. */
    public synchronized void seed(@NonNull String userId, @NonNull Device device) {
        others.computeIfAbsent(userId, k -> new ArrayList<>()).add(device);
    }

    @NonNull
    @Override
    public synchronized List<Device> getDevices(@NonNull String userId) {
        List<Device> result = new ArrayList<>();
        result.add(new Device(currentId, currentName, currentLocation, clock.instant(), true));
        List<Device> rest = new ArrayList<>(others.getOrDefault(userId, new ArrayList<>()));
        rest.sort(Comparator.comparing(Device::getLastActiveAt).reversed());
        result.addAll(rest);
        return result;
    }

    @NonNull
    @Override
    public synchronized RemoveResult remove(@NonNull String userId, @NonNull String deviceId) {
        if (deviceId.equals(currentId)) {
            return RemoveResult.CURRENT_DEVICE;
        }
        List<Device> list = others.get(userId);
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getId().equals(deviceId)) {
                    list.remove(i);
                    return RemoveResult.REMOVED;
                }
            }
        }
        return RemoveResult.NOT_FOUND;
    }

    @Override
    public synchronized boolean isTrusted(@NonNull String userId, @NonNull String deviceId) {
        if (deviceId.equals(currentId)) {
            return true;
        }
        for (Device device : others.getOrDefault(userId, new ArrayList<>())) {
            if (device.getId().equals(deviceId)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized void trust(@NonNull String userId, @NonNull Device device) {
        if (device.getId().equals(currentId) || isTrusted(userId, device.getId())) {
            return;
        }
        seed(userId, device);
    }
}
