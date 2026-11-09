package com.example.mobilebanking.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.customer.AuthMethod;

import org.junit.Test;

public class AuthDecisionTest {

    @Test
    public void largeTransaction_needsBothOtpAndFace() {
        assertEquals(AuthDecision.Missing.OTP, AuthDecision.decide(true, false, false).getMissing());
        assertEquals(AuthDecision.Missing.OTP, AuthDecision.decide(true, false, true).getMissing());
        assertEquals(AuthDecision.Missing.FACE, AuthDecision.decide(true, true, false).getMissing());
        assertEquals(AuthMethod.OTP_FACE, AuthDecision.decide(true, true, true).getMethod());
    }

    @Test
    public void smallTransaction_otpOrFaceOnly() {
        assertEquals(AuthMethod.OTP, AuthDecision.decide(false, true, false).getMethod());
        assertEquals(AuthMethod.OTP_FACE, AuthDecision.decide(false, true, true).getMethod());
        assertEquals(AuthMethod.FACE, AuthDecision.decide(false, false, true).getMethod());
        AuthDecision none = AuthDecision.decide(false, false, false);
        assertFalse(none.isAuthenticated());
        assertNull(none.getMethod());
        assertEquals(AuthDecision.Missing.OTP, none.getMissing());
    }

    @Test
    public void authenticatedDecision_hasNoMissingStep() {
        assertTrue(AuthDecision.decide(false, false, true).isAuthenticated());
        assertNull(AuthDecision.decide(false, false, true).getMissing());
    }

    @Test
    public void forRecording_defaultsToOtpAndKeepsWhatCustomerDid() {
        assertEquals(AuthMethod.OTP, AuthDecision.forRecording(false, false, false));
        assertEquals(AuthMethod.OTP_FACE, AuthDecision.forRecording(true, false, false));
        assertEquals(AuthMethod.FACE, AuthDecision.forRecording(false, false, true));
        assertEquals(AuthMethod.OTP_FACE, AuthDecision.forRecording(false, true, true));
    }
}
