package com.example.mobilebanking.testing;

import com.example.mobilebanking.data.identity.MockOtpVerifier;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MockVerifiersTest {

    @Test
    public void otp_acceptsOnlyTheFixedCode() {
        MockOtpVerifier verifier = new MockOtpVerifier();
        assertTrue(verifier.verify("u1", MockOtpVerifier.ACCEPTED_CODE));
        assertFalse(verifier.verify("u1", "000000"));
        assertFalse(verifier.verify("u1", ""));
        assertFalse(verifier.verify("u1", MockOtpVerifier.ACCEPTED_CODE + "0"));
    }
}
