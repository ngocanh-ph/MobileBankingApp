package com.example.mobilebanking.domain.service.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

/** TOTP theo RFC 6238 (Phụ lục B, HMAC-SHA1, secret ASCII "12345678901234567890") và cửa sổ kiểm tra +-1 bước. */
public class TotpTest {

    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    // ---- Test vector RFC 6238 (bản 8 chữ số trong RFC, bản 6 chữ số là 6 số cuối) ----

    @Test
    public void rfc6238_vectors_eightDigits() {
        assertEquals("94287082", Totp.generate(SECRET, 59L, 8));
        assertEquals("07081804", Totp.generate(SECRET, 1_111_111_109L, 8));
        assertEquals("14050471", Totp.generate(SECRET, 1_111_111_111L, 8));
        assertEquals("89005924", Totp.generate(SECRET, 1_234_567_890L, 8));
        assertEquals("69279037", Totp.generate(SECRET, 2_000_000_000L, 8));
        assertEquals("65353130", Totp.generate(SECRET, 20_000_000_000L, 8));
    }

    @Test
    public void rfc6238_vectors_sixDigits() {
        assertEquals("287082", Totp.generate(SECRET, 59L));
        assertEquals("081804", Totp.generate(SECRET, 1_111_111_109L));
        assertEquals("050471", Totp.generate(SECRET, 1_111_111_111L));
        assertEquals("005924", Totp.generate(SECRET, 1_234_567_890L));
        assertEquals("279037", Totp.generate(SECRET, 2_000_000_000L));
        assertEquals("353130", Totp.generate(SECRET, 20_000_000_000L));
    }

    @Test
    public void rfc4226_hotpVectors_checkTheDynamicTruncation() {
        String[] expected = {"755224", "287082", "359152", "969429", "338314", "254676", "287922", "162583",
                "399871", "520489"};
        for (int counter = 0; counter < expected.length; counter++) {
            assertEquals("HOTP counter " + counter, expected[counter], Totp.generateForCounter(SECRET, counter, 6));
        }
    }

    @Test
    public void codeKeepsLeadingZeros() {
        assertEquals("005924", Totp.generate(SECRET, 1_234_567_890L));
        assertEquals(6, Totp.generate(SECRET, 1_234_567_890L).length());
    }

    @Test
    public void stepBoundaries() {
        assertEquals(0, Totp.counterOf(0));
        assertEquals(0, Totp.counterOf(29));
        assertEquals(1, Totp.counterOf(30));
        assertEquals(1, Totp.counterOf(59));
        assertEquals(2, Totp.counterOf(60));
        // đầu bước còn 30 giây, cuối bước còn 1 giây
        assertEquals(30, Totp.secondsRemaining(60));
        assertEquals(1, Totp.secondsRemaining(89));
        assertEquals(30, Totp.secondsRemaining(90));
        // cùng mã trong cả bước, đổi mã đúng ở ranh giới
        assertEquals(Totp.generate(SECRET, 30), Totp.generate(SECRET, 59));
        assertFalse(Totp.generate(SECRET, 59).equals(Totp.generate(SECRET, 60)));
    }

    // ---- Cửa sổ +-1 bước ----

    @Test
    public void currentStepIsAccepted() {
        assertTrue(Totp.verify(SECRET, "287082", 59L));
        assertTrue(Totp.verify(SECRET, "287082", 30L));
    }

    @Test
    public void previousStepIsAcceptedAtTheStartAndEndOfTheWindow() {
        // mã của bước 1 (giây 30..59) còn được nhận khi đồng hồ đã sang bước 2 (60..89)
        assertTrue(Totp.verify(SECRET, "287082", 60L));
        assertTrue(Totp.verify(SECRET, "287082", 89L));
    }

    @Test
    public void nextStepIsAcceptedForClockSkew() {
        String nextStep = Totp.generate(SECRET, 60L); // bước 2
        assertTrue(Totp.verify(SECRET, nextStep, 59L)); // đồng hồ máy kia nhanh hơn một bước
        assertTrue(Totp.verify(SECRET, nextStep, 30L));
    }

    @Test
    public void twoStepsAwayIsRejected() {
        // bước 1 so với đồng hồ ở bước 3 (giây 90) là lệch 2 bước
        assertFalse(Totp.verify(SECRET, "287082", 90L));
        assertFalse(Totp.verify(SECRET, "287082", 3_600L));
        String twoAhead = Totp.generate(SECRET, 120L); // bước 4
        assertFalse(Totp.verify(SECRET, twoAhead, 59L)); // đồng hồ ở bước 1
    }

    @Test
    public void windowZeroOnlyAcceptsTheCurrentStep() {
        assertTrue(Totp.verify(SECRET, "287082", 59L, 0));
        assertFalse(Totp.verify(SECRET, "287082", 60L, 0));
    }

    @Test
    public void wrongOrMalformedCodesAreRejected() {
        assertFalse(Totp.verify(SECRET, "000000", 59L));
        assertFalse(Totp.verify(SECRET, "28708", 59L));
        assertFalse(Totp.verify(SECRET, "2870822", 59L));
        assertFalse(Totp.verify(SECRET, "", 59L));
        assertFalse(Totp.verify(SECRET, "abcdef", 59L));
        assertFalse(Totp.verify(SECRET, "287082", 59L, -1));
    }

    @Test
    public void anotherSecretNeverMatches() {
        byte[] other = "ABCDEFGHIJKLMNOPQRST".getBytes(StandardCharsets.US_ASCII);
        assertFalse(Totp.verify(other, "287082", 59L));
    }
}
