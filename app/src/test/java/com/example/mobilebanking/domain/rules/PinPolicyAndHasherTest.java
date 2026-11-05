package com.example.mobilebanking.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PinPolicyAndHasherTest {

    // ---- PinPolicy ----

    @Test
    public void goodPinsAreAccepted() {
        for (String pin : new String[]{"135792", "483915", "290417", "100000", "121212", "120120", "000001",
                "123450", "246802"}) {
            assertNull("PIN " + pin + " phải hợp lệ", PinPolicy.validate(pin));
            assertTrue(PinPolicy.isValid(pin));
        }
    }

    @Test
    public void mustBeExactlySixDigits() {
        for (String pin : new String[]{null, "", "1", "12345", "1234567", "12 456", "12345a", "١٢٣٤٥٦", "-12345"}) {
            assertEquals("PIN " + pin, PinPolicy.Error.NOT_SIX_DIGITS, PinPolicy.validate(pin));
        }
    }

    @Test
    public void allSameDigitsAreRejected() {
        for (int d = 0; d <= 9; d++) {
            String pin = String.valueOf(d).repeat(6);
            assertEquals(PinPolicy.Error.ALL_SAME_DIGITS, PinPolicy.validate(pin));
        }
    }

    @Test
    public void ascendingAndDescendingRunsAreRejected() {
        for (String pin : new String[]{"123456", "234567", "345678", "456789", "567890", "678901", "789012",
                "890123", "901234", "012345"}) {
            assertEquals("tăng " + pin, PinPolicy.Error.SEQUENTIAL, PinPolicy.validate(pin));
        }
        for (String pin : new String[]{"654321", "987654", "876543", "765432", "543210", "432109", "321098",
                "210987", "109876", "098765"}) {
            assertEquals("giảm " + pin, PinPolicy.Error.SEQUENTIAL, PinPolicy.validate(pin));
        }
    }

    @Test
    public void almostSequentialPinsAreAllowed() {
        assertNull(PinPolicy.validate("123457"));
        assertNull(PinPolicy.validate("123465"));
        assertNull(PinPolicy.validate("654322"));
    }

    // ---- PinHasher (số vòng nhỏ cho nhanh) ----

    private final PinHasher hasher = new PinHasher(1_000);

    @Test
    public void hashMatchesTheSamePinOnly() {
        String stored = hasher.hash("483915");
        assertTrue(hasher.matches("483915", stored));
        assertFalse(hasher.matches("483916", stored));
        assertFalse(hasher.matches("", stored));
        assertFalse(hasher.matches("4839150", stored));
    }

    @Test
    public void saltIsRandomSoTheSamePinHashesDifferently() {
        String a = hasher.hash("483915");
        String b = hasher.hash("483915");
        assertNotEquals(a, b);
        assertTrue(hasher.matches("483915", a));
        assertTrue(hasher.matches("483915", b));
    }

    @Test
    public void storedFormatCarriesAlgorithmIterationsSaltAndHash_neverThePin() {
        String stored = hasher.hash("483915");
        String[] parts = stored.split("\\$");
        assertEquals(4, parts.length);
        assertEquals("pbkdf2-sha256", parts[0]);
        assertEquals("1000", parts[1]);
        assertFalse(stored.contains("483915"));
    }

    @Test
    public void iterationCountIsReadFromTheStoredStringSoOldPinsSurviveADefaultChange() {
        String stored = new PinHasher(2_000).hash("483915");
        assertTrue(new PinHasher(1_000).matches("483915", stored));
        assertTrue(new PinHasher().matches("483915", stored));
    }

    @Test
    public void garbageOrMissingStoredValuesNeverMatchAndNeverThrow() {
        for (String stored : new String[]{null, "", "abc", "pbkdf2-sha256$x$y$z", "pbkdf2-sha256$1000$AAAA$BBBB",
                "md5$1000$AAAA$BBBB", "pbkdf2-sha256$0$AAAA$BBBB", "pbkdf2-sha256$99999999$AAAA$BBBB",
                "pbkdf2-sha256$1000$%%%$%%%", "salt-only-sha256-legacy-base64-value=="}) {
            assertFalse("stored=" + stored, hasher.matches("483915", stored));
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonsenseIterationCounts() {
        new PinHasher(0);
    }

    @Test
    public void birthDatePin_isRejectedInCommonLayouts() {
        java.time.LocalDate dob = java.time.LocalDate.of(1999, 5, 12);
        assertTrue(PinPolicy.matchesBirthDate("120599", dob));
        assertTrue(PinPolicy.matchesBirthDate("990512", dob));
        assertTrue(PinPolicy.matchesBirthDate("051299", dob));
        assertFalse(PinPolicy.matchesBirthDate("482915", dob));
        assertFalse(PinPolicy.matchesBirthDate("120599", null));
        assertFalse(PinPolicy.matchesBirthDate(null, dob));
    }
}
