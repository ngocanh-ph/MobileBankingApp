package com.example.mobilebanking.testing;

import com.example.mobilebanking.data.simulation.DebugFixedOtp;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MockVerifiersTest {

    @Test
    public void otp_acceptsOnlyTheFixedCode() {
        DebugFixedOtp verifier = new DebugFixedOtp();
        assertTrue(verifier.verify("u1", DebugFixedOtp.ACCEPTED_CODE));
        assertFalse(verifier.verify("u1", "000000"));
        assertFalse(verifier.verify("u1", ""));
        assertFalse(verifier.verify("u1", DebugFixedOtp.ACCEPTED_CODE + "0"));
    }
}
