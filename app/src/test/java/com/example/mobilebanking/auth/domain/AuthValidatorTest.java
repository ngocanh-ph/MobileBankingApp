package com.example.mobilebanking.auth.domain;

import com.example.mobilebanking.common.domain.ValidationError;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class AuthValidatorTest {

    @Test
    public void loginId_acceptsPhoneCitizenIdAndOfficerUsername() {
        assertNull(AuthValidator.validateLoginId("0901234567"));
        assertNull(AuthValidator.validateLoginId("0901 234 567"));
        assertNull(AuthValidator.validateLoginId("079201001234"));
        assertNull(AuthValidator.validateLoginId("officer01"));
    }

    @Test
    public void loginId_rejectsEmptyAndBadFormat() {
        assertEquals(ValidationError.EMPTY, AuthValidator.validateLoginId("   "));
        assertEquals(ValidationError.EMPTY, AuthValidator.validateLoginId(null));
        assertEquals(ValidationError.INVALID_FORMAT, AuthValidator.validateLoginId("12345"));
        assertEquals(ValidationError.INVALID_FORMAT, AuthValidator.validateLoginId("1901234567"));
        assertEquals(ValidationError.INVALID_FORMAT, AuthValidator.validateLoginId("a b"));
        assertEquals(ValidationError.INVALID_FORMAT, AuthValidator.validateLoginId("ab"));
    }

    @Test
    public void password_requiresAtLeastEightCharacters() {
        assertNull(AuthValidator.validatePassword("Mav@12345"));
        assertEquals(ValidationError.EMPTY, AuthValidator.validatePassword(""));
        assertEquals(ValidationError.TOO_SHORT, AuthValidator.validatePassword("Mav@123"));
    }

    @Test
    public void phone_mustBeTenDigitsStartingWithZero() {
        assertNull(AuthValidator.validatePhone("0901 234 567"));
        assertEquals(ValidationError.EMPTY, AuthValidator.validatePhone(""));
        assertEquals(ValidationError.INVALID_FORMAT, AuthValidator.validatePhone("090123456"));
        assertEquals(ValidationError.INVALID_FORMAT, AuthValidator.validatePhone("1901234567"));
    }

    @Test
    public void otpAndPin_mustBeSixDigits() {
        assertNull(AuthValidator.validateOtp("123456"));
        assertNull(AuthValidator.validatePin("000000"));
        assertEquals(ValidationError.INCOMPLETE, AuthValidator.validateOtp("12345"));
        assertEquals(ValidationError.INCOMPLETE, AuthValidator.validateOtp("12345a"));
        assertEquals(ValidationError.INCOMPLETE, AuthValidator.validatePin(null));
    }
}
