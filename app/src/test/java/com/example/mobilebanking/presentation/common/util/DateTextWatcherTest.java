package com.example.mobilebanking.presentation.common.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DateTextWatcherTest {

    @Test
    public void format_insertsSlashesAsDigitsArrive() {
        assertEquals("", DateTextWatcher.format(""));
        assertEquals("25", DateTextWatcher.format("25"));
        assertEquals("25/1", DateTextWatcher.format("251"));
        assertEquals("25/11", DateTextWatcher.format("2511"));
        assertEquals("25/11/2", DateTextWatcher.format("25112"));
        assertEquals("25/11/2005", DateTextWatcher.format("25112005"));
    }

    @Test
    public void format_ignoresNonDigitsAndTruncatesToEightDigits() {
        assertEquals("25/11/2005", DateTextWatcher.format("25/11/2005"));
        assertEquals("25/11/2005", DateTextWatcher.format("251120059999"));
        assertEquals("25/11/2005", DateTextWatcher.format("25-11-2005"));
    }
}
