package com.example.mobilebanking.presentation.common.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MoneyWordsTest {

    @Test
    public void readsRoundAmounts() {
        assertEquals("Hai triệu đồng", MoneyWords.toWords(2_000_000));
        assertEquals("Một tỷ đồng", MoneyWords.toWords(1_000_000_000));
        assertEquals("Mười đồng", MoneyWords.toWords(10));
        assertEquals("Một nghìn đồng", MoneyWords.toWords(1_000));
    }

    @Test
    public void readsUnitsWithMotLamAndLe() {
        assertEquals("Hai mươi mốt đồng", MoneyWords.toWords(21));
        assertEquals("Hai mươi lăm đồng", MoneyWords.toWords(25));
        assertEquals("Mười lăm đồng", MoneyWords.toWords(15));
        assertEquals("Mười một đồng", MoneyWords.toWords(11));
        assertEquals("Một trăm lẻ năm đồng", MoneyWords.toWords(105));
        assertEquals("Năm đồng", MoneyWords.toWords(5));
    }

    @Test
    public void readsMultiGroupAmounts() {
        assertEquals("Một triệu hai trăm năm mươi nghìn đồng", MoneyWords.toWords(1_250_000));
        assertEquals("Mười hai triệu ba trăm bốn mươi lăm nghìn sáu trăm bảy mươi tám đồng",
                MoneyWords.toWords(12_345_678));
        assertEquals("Năm mươi triệu đồng", MoneyWords.toWords(50_000_000));
    }

    @Test
    public void skipsEmptyMiddleGroupsAndKeepsZeroHundreds() {
        assertEquals("Một triệu không trăm năm mươi đồng", MoneyWords.toWords(1_000_050));
        assertEquals("Một nghìn không trăm lẻ một đồng", MoneyWords.toWords(1_001));
        assertEquals("Một tỷ không trăm lẻ một đồng", MoneyWords.toWords(1_000_000_001));
    }

    @Test
    public void zeroAndNegative() {
        assertEquals("Không đồng", MoneyWords.toWords(0));
        assertEquals("Không đồng", MoneyWords.toWords(-5));
    }
}
