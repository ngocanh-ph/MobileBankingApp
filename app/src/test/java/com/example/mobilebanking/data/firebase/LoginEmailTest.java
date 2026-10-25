package com.example.mobilebanking.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LoginEmailTest {

    @Test
    public void phoneBecomesFakeEmail() {
        assertEquals("0901234567@mavbank.app", LoginEmail.fromLoginId("0901234567"));
    }

    @Test
    public void whitespaceAndCaseAreNormalized() {
        assertEquals("0901234567@mavbank.app", LoginEmail.fromLoginId(" 0901 234 567 "));
        assertEquals("officer01@mavbank.app", LoginEmail.fromLoginId("Officer01"));
    }

    @Test
    public void citizenIdIsNotSupportedForFirebaseLogin() {
        assertFalse(LoginEmail.isSupportedLoginId("079201001234"));
        assertTrue(LoginEmail.isSupportedLoginId("0901234567"));
        assertTrue(LoginEmail.isSupportedLoginId("officer01"));
    }
}
