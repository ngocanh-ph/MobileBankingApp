package com.example.mobilebanking.domain.model.banking;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PercentTest {

    @Test
    public void format_usesCommaAndDropsTrailingZeros() {
        assertEquals("5,2%", Percent.format(5.2));
        assertEquals("8,5%", Percent.format(8.5));
        assertEquals("9%", Percent.format(9.0));
        assertEquals("12,75%", Percent.format(12.75));
    }

    @Test
    public void parse_acceptsCommaOrDot() {
        assertEquals(8.5, Percent.parse("8,5"), 0.0);
        assertEquals(8.5, Percent.parse("8.5"), 0.0);
        assertEquals(9.0, Percent.parse(" 9 "), 0.0);
        assertEquals(-1, Percent.parse(""), 0.0);
        assertEquals(-1, Percent.parse("abc"), 0.0);
    }
}
