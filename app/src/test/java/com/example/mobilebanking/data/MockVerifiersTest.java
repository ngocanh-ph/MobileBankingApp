package com.example.mobilebanking.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.security.LivenessChallenge;

import org.junit.Test;

import java.util.Arrays;

public class MockVerifiersTest {

    @Test
    public void otp_acceptsOnlyTheFixedCode() {
        MockOtpVerifier verifier = new MockOtpVerifier();
        assertTrue(verifier.verify("u1", MockOtpVerifier.ACCEPTED_CODE));
        assertFalse(verifier.verify("u1", "000000"));
        assertFalse(verifier.verify("u1", ""));
        assertFalse(verifier.verify("u1", MockOtpVerifier.ACCEPTED_CODE + "0"));
    }

    @Test
    public void otpCodeIsDeclaredInOnePlaceAndSharedWithDeviceOtp() {
        assertEquals(MockOtpVerifier.ACCEPTED_CODE, MockAuthRepository.MOCK_OTP);
    }

    @Test
    public void face_simulatesSuccessfulLivenessWithThreeSteps() {
        MockFaceVerifier verifier = new MockFaceVerifier();
        assertEquals(Arrays.asList(LivenessChallenge.LOOK_STRAIGHT, LivenessChallenge.BLINK, LivenessChallenge.TURN_LEFT),
                verifier.challenges());
        assertTrue(verifier.verify("u1"));
    }
}
