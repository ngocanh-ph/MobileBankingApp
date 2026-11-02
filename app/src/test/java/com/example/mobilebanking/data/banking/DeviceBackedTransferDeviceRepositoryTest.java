package com.example.mobilebanking.data.banking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.identity.Device;
import com.example.mobilebanking.domain.repository.identity.DeviceRepository;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class DeviceBackedTransferDeviceRepositoryTest {

    private static final String UID = "u1";
    private static final String HERE = "dev-here";

    /** Chỉ biết tập thiết bị tin cậy; isTrustedNow đọc từ đó giống bản Firebase đọc bộ nhớ đệm. */
    private static final class FakeDevices implements DeviceRepository {
        final Set<String> trusted = new HashSet<>();

        @NonNull
        @Override
        public List<Device> getDevices(@NonNull String userId) {
            return Collections.emptyList();
        }

        @NonNull
        @Override
        public RemoveResult remove(@NonNull String userId, @NonNull String deviceId) {
            return RemoveResult.NOT_FOUND;
        }

        @Override
        public boolean isTrusted(@NonNull String userId, @NonNull String deviceId) {
            return trusted.contains(userId + "/" + deviceId);
        }

        @Override
        public void trust(@NonNull String userId, @NonNull Device device) {
        }
    }

    private final FakeDevices devices = new FakeDevices();
    private final AtomicBoolean simulate = new AtomicBoolean();
    private final DeviceBackedTransferDeviceRepository repository =
            new DeviceBackedTransferDeviceRepository(devices, HERE, simulate::get);

    @Test
    public void trustedCurrentDevice_isNotNew() {
        devices.trusted.add(UID + "/" + HERE);
        assertFalse(repository.isNewDeviceForTransfer(UID));
    }

    @Test
    public void untrustedOrUnknownCurrentDevice_isNew() {
        assertTrue(repository.isNewDeviceForTransfer(UID));
        devices.trusted.add(UID + "/other-device");
        assertTrue(repository.isNewDeviceForTransfer(UID)); // máy khác tin cậy không làm máy này tin cậy
    }

    @Test
    public void trustIsPerUser() {
        devices.trusted.add("u2/" + HERE);
        assertTrue(repository.isNewDeviceForTransfer(UID));
        assertFalse(repository.isNewDeviceForTransfer("u2"));
    }

    @Test
    public void debugSwitchForcesNewDeviceEvenWhenTrusted() {
        devices.trusted.add(UID + "/" + HERE);
        simulate.set(true);
        assertEquals(true, repository.isNewDeviceForTransfer(UID));
    }
}
