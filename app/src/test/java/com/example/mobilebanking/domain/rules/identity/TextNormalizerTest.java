package com.example.mobilebanking.domain.rules.identity;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TextNormalizerTest {

    @Test
    public void removeDiacritics_handlesVietnamese() {
        assertEquals("Tran Minh Khoa", TextNormalizer.removeDiacritics("Trần Minh Khoa"));
        assertEquals("Dang Van Lam", TextNormalizer.removeDiacritics("Đặng Văn Lâm"));
        assertEquals("PHAM NGOC ANH", TextNormalizer.removeDiacritics("PHẠM NGỌC ANH"));
    }

    @Test
    public void removeDiacritics_nullIsEmpty() {
        assertEquals("", TextNormalizer.removeDiacritics(null));
    }

    @Test
    public void forSearch_lowercasesAndCollapsesSpaces() {
        assertEquals("le thu ha", TextNormalizer.forSearch("  Lê   Thu Hà "));
        assertEquals("mb bank", TextNormalizer.forSearch("MB Bank"));
    }
}
