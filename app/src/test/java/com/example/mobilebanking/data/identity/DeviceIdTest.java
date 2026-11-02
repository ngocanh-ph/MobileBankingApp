package com.example.mobilebanking.data.identity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DeviceIdTest {

    @Test
    public void derive_isStable32HexAndDoesNotLeakAndroidId() {
        String id = DeviceId.derive("abcdef0123456789", "uuid-1");
        assertEquals(32, id.length());
        assertTrue(id.matches("[0-9a-f]{32}"));
        assertEquals(id, DeviceId.derive("abcdef0123456789", "uuid-1"));
        assertTrue(!id.contains("abcdef0123456789"));
    }

    @Test
    public void derive_changesWhenInstallUuidOrAndroidIdChanges() {
        String base = DeviceId.derive("android-1", "uuid-1");
        assertNotEquals(base, DeviceId.derive("android-1", "uuid-2"));
        assertNotEquals(base, DeviceId.derive("android-2", "uuid-1"));
    }

    @Test
    public void derive_worksWhenAndroidIdIsMissing() {
        String id = DeviceId.derive(null, "uuid-1");
        assertEquals(32, id.length());
        assertNotEquals(id, DeviceId.derive(null, "uuid-2"));
    }
}
