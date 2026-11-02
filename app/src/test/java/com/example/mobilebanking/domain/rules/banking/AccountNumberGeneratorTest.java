package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.rules.identity.AuthValidator;
import com.example.mobilebanking.domain.rules.officer.TempPasswordGenerator;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class AccountNumberGeneratorTest {

    @Test
    public void generatesTenDigitsNotStartingWithZero() {
        Random random = new Random(42);
        for (int i = 0; i < 500; i++) {
            String number = AccountNumberGenerator.generate(random, taken -> false);
            assertTrue(number, AccountNumberRule.isValidInternal(number));
            assertFalse(number, number.startsWith("0"));
        }
    }

    @Test
    public void neverReturnsAnAlreadyTakenNumber() {
        Set<String> used = new HashSet<>();
        Random random = new Random(7);
        for (int i = 0; i < 2_000; i++) {
            String number = AccountNumberGenerator.generate(random, used::contains);
            assertTrue("trùng: " + number, used.add(number));
        }
    }

    @Test
    public void retriesWhenFirstCandidateIsTaken() {
        String first = AccountNumberGenerator.generate(new Random(1), taken -> false);
        String second = AccountNumberGenerator.generate(new Random(1), taken -> taken.equals(first));
        assertFalse(first.equals(second));
        assertTrue(AccountNumberRule.isValidInternal(second));
    }

    @Test(expected = IllegalStateException.class)
    public void failsClearlyWhenEverythingIsTaken() {
        AccountNumberGenerator.generate(new Random(1), taken -> true);
    }

    @Test
    public void tempPassword_hasPrefixLengthAndADigit() {
        Random random = new Random(3);
        for (int i = 0; i < 200; i++) {
            String password = TempPasswordGenerator.generate(random);
            assertTrue(password.startsWith(TempPasswordGenerator.PREFIX));
            assertEquals(TempPasswordGenerator.PREFIX.length() + TempPasswordGenerator.RANDOM_LENGTH,
                    password.length());
            assertTrue(password, password.substring(TempPasswordGenerator.PREFIX.length()).matches(".*[2-9].*"));
            assertFalse(password, password.matches(".*[0O1lI].*"));
            assertEquals(null, AuthValidator.validatePassword(password));
        }
    }
}
