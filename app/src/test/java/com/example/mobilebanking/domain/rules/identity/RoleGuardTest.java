package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.Role;
import com.example.mobilebanking.domain.model.identity.User;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RoleGuardTest {

    @Test
    public void onlyOfficerMayEnterOfficerArea() {
        User officer = new User("off-1", "Trần Minh Quân", null, Role.OFFICER, null);
        User customer = new User("cus-1", "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER, "0012345");
        assertTrue(RoleGuard.canAccessOfficer(officer));
        assertFalse(RoleGuard.canAccessOfficer(customer));
        assertFalse(RoleGuard.canAccessOfficer(null));
    }
}
