package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.rules.identity.ValidationError;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class LoanInputRuleTest {

    @Test
    public void principal_mustBeWithinRange() {
        assertEquals(ValidationError.EMPTY, LoanInputRule.validatePrincipal(0));
        assertEquals(ValidationError.OUT_OF_RANGE, LoanInputRule.validatePrincipal(9_999_999L));
        assertNull(LoanInputRule.validatePrincipal(10_000_000L));
        assertNull(LoanInputRule.validatePrincipal(850_000_000L));
        assertNull(LoanInputRule.validatePrincipal(50_000_000_000L));
        assertEquals(ValidationError.OUT_OF_RANGE, LoanInputRule.validatePrincipal(50_000_000_001L));
    }

    @Test
    public void years_betweenOneAndThirty() {
        assertEquals(ValidationError.EMPTY, LoanInputRule.validateYears(0));
        assertNull(LoanInputRule.validateYears(1));
        assertNull(LoanInputRule.validateYears(30));
        assertEquals(ValidationError.OUT_OF_RANGE, LoanInputRule.validateYears(31));
    }

    @Test
    public void rate_positiveAndAtMostThirty() {
        assertEquals(ValidationError.EMPTY, LoanInputRule.validateRate(-1));
        assertEquals(ValidationError.OUT_OF_RANGE, LoanInputRule.validateRate(0));
        assertNull(LoanInputRule.validateRate(8.5));
        assertNull(LoanInputRule.validateRate(30));
        assertEquals(ValidationError.OUT_OF_RANGE, LoanInputRule.validateRate(30.1));
    }
}
