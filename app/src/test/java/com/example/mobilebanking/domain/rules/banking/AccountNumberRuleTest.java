package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.Account;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;

public class AccountNumberRuleTest {

    @Test
    public void internal_mustBeExactlyTenDigits() {
        assertTrue(AccountNumberRule.isValidInternal("3344345334"));
        assertFalse(AccountNumberRule.isValidInternal("334434533"));
        assertFalse(AccountNumberRule.isValidInternal("33443453343"));
        assertFalse(AccountNumberRule.isValidInternal("334434533433"));
        assertFalse(AccountNumberRule.isValidInternal("33443453a4"));
        assertFalse(AccountNumberRule.isValidInternal(null));
    }

    @Test
    public void external_allowsEightToSixteenDigits() {
        assertTrue(AccountNumberRule.isValidExternal("12345678"));
        assertTrue(AccountNumberRule.isValidExternal("1234567890123456"));
        assertFalse(AccountNumberRule.isValidExternal("1234567"));
        assertFalse(AccountNumberRule.isValidExternal("12345678901234567"));
        assertFalse(AccountNumberRule.isValidExternal("1234 5678"));
    }

    @Test
    public void format_groupsFourFourTwo() {
        assertEquals("3344 3453 34", AccountNumberRule.format("3344345334"));
        assertEquals("7788 1209 44", AccountNumberRule.format("7788120944"));
        assertEquals("1234 5678", AccountNumberRule.format("12345678"));
    }

    @Test
    public void account_formatsItsNumberAndRejectsBadLength() {
        Account account = Account.checking("3344345334", "uid", "Thanh toán chính", 4_055_000L);
        assertEquals("3344 3453 34", account.getFormattedNumber());
    }

    @Test(expected = IllegalArgumentException.class)
    public void account_rejectsTwelveDigitNumber() {
        Account.saving("334434533433", "uid", "Tiết kiệm", 1L, 5.2, 6, LocalDate.of(2026, 10, 15));
    }
}
