package com.example.mobilebanking.domain.rules.officer;

import com.example.mobilebanking.domain.rules.identity.ValidationError;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.time.LocalDate;

public class CustomerValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 17);

    @Test
    public void fullName_needsTwoWordsWithoutDigits() {
        assertNull(CustomerValidator.validateFullName("Phạm Ngọc Anh"));
        assertNull(CustomerValidator.validateFullName("  Phạm   Ngọc Anh "));
        assertEquals(ValidationError.EMPTY, CustomerValidator.validateFullName("   "));
        assertEquals(ValidationError.EMPTY, CustomerValidator.validateFullName(null));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateFullName("Anh"));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateFullName("Phạm Ngọc 2"));
    }

    @Test
    public void normalizeName_collapsesSpaces() {
        assertEquals("Phạm Ngọc Anh", CustomerValidator.normalizeName("  Phạm   Ngọc  Anh "));
    }

    @Test
    public void nationalId_isTwelveDigitsSpacesAllowed() {
        assertNull(CustomerValidator.validateNationalId("079305001234"));
        assertNull(CustomerValidator.validateNationalId("079 305 001234"));
        assertEquals(ValidationError.EMPTY, CustomerValidator.validateNationalId(""));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateNationalId("07930500123"));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateNationalId("0793050012345"));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateNationalId("07930500123a"));
        assertEquals("079305001234", CustomerValidator.normalizeDigits("079 305 001234"));
    }

    @Test
    public void phone_isTenDigitsStartingWithZero() {
        assertNull(CustomerValidator.validatePhone("0901234567"));
        assertNull(CustomerValidator.validatePhone("0901 234 567"));
        assertEquals(ValidationError.EMPTY, CustomerValidator.validatePhone(""));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validatePhone("1901234567"));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validatePhone("090123456"));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validatePhone("09012345678"));
    }

    @Test
    public void dateOfBirth_mustBeRealPastDateAndAdult() {
        assertNull(CustomerValidator.validateDateOfBirth("25/11/2005", TODAY));
        assertNull(CustomerValidator.validateDateOfBirth("17/10/2008", TODAY)); // đúng 18 tuổi hôm nay
        assertEquals(ValidationError.OUT_OF_RANGE, CustomerValidator.validateDateOfBirth("18/10/2008", TODAY));
        assertEquals(ValidationError.OUT_OF_RANGE, CustomerValidator.validateDateOfBirth("01/01/2030", TODAY));
        assertEquals(ValidationError.OUT_OF_RANGE, CustomerValidator.validateDateOfBirth("01/01/1900", TODAY));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateDateOfBirth("31/02/2000", TODAY));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateDateOfBirth("2000-01-01", TODAY));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateDateOfBirth("1/1/2000", TODAY));
        assertEquals(ValidationError.EMPTY, CustomerValidator.validateDateOfBirth("", TODAY));
    }

    @Test
    public void parseDate_isStrict() {
        assertEquals(LocalDate.of(2005, 11, 25), CustomerValidator.parseDate("25/11/2005"));
        assertNull(CustomerValidator.parseDate("29/02/2007"));
        assertEquals(LocalDate.of(2004, 2, 29), CustomerValidator.parseDate("29/02/2004"));
        assertNull(CustomerValidator.parseDate(null));
    }

    @Test
    public void email_isOptionalButMustLookValid() {
        assertNull(CustomerValidator.validateEmail(""));
        assertNull(CustomerValidator.validateEmail(null));
        assertNull(CustomerValidator.validateEmail("anh.pham@email.com"));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateEmail("anh.pham@"));
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateEmail("anh.pham.email.com"));
    }

    @Test
    public void address_isOptionalWithLengthCap() {
        assertNull(CustomerValidator.validateAddress(""));
        assertNull(CustomerValidator.validateAddress("12 Nguyễn Văn Linh, Q.7, TP.HCM"));
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i <= CustomerValidator.MAX_ADDRESS_LENGTH; i++) {
            tooLong.append('a');
        }
        assertEquals(ValidationError.INVALID_FORMAT, CustomerValidator.validateAddress(tooLong.toString()));
    }
}
