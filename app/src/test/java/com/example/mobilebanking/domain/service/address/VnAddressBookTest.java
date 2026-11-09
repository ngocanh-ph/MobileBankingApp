package com.example.mobilebanking.domain.service.address;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

public class VnAddressBookTest {

    private static final String SAMPLE = "[{\"n\":\"TP. Hồ Chí Minh\",\"w\":[\"P. Bến Nghé\",\"P. Tân Hưng\"]},"
            + "{\"n\":\"Hà Nội\",\"w\":[\"P. Ba Đình\"]}]";

    @Test
    public void parse_keepsProvinceOrderAndWards() throws Exception {
        VnAddressBook book = VnAddressBook.parse(SAMPLE);
        assertEquals(Arrays.asList("TP. Hồ Chí Minh", "Hà Nội"), book.provinces());
        assertEquals(Arrays.asList("P. Bến Nghé", "P. Tân Hưng"), book.wardsOf("TP. Hồ Chí Minh"));
        assertTrue(book.wardsOf("Không có").isEmpty());
    }

    @Test
    public void filter_ignoresDiacriticsAndCase() throws Exception {
        List<String> wards = VnAddressBook.parse(SAMPLE).wardsOf("TP. Hồ Chí Minh");
        assertEquals(Arrays.asList("P. Tân Hưng"), VnAddressBook.filter(wards, "tan hung"));
        assertEquals(Arrays.asList("P. Bến Nghé"), VnAddressBook.filter(wards, "BEN"));
        assertEquals(wards, VnAddressBook.filter(wards, "  "));
    }

    @Test
    public void compose_skipsEmptyParts() {
        assertEquals("19 Nguyễn Hữu Thọ, P. Tân Hưng, TP. Hồ Chí Minh",
                VnAddressBook.compose("19 Nguyễn Hữu Thọ", "P. Tân Hưng", "TP. Hồ Chí Minh"));
        assertEquals("P. Tân Hưng, TP. Hồ Chí Minh", VnAddressBook.compose(" ", "P. Tân Hưng", "TP. Hồ Chí Minh"));
    }

    /** File asset thật phải đọc được: 34 tỉnh/thành, HCM đứng đầu, mọi tỉnh có phường/xã. */
    @Test
    public void bundledAsset_isValid() throws Exception {
        File asset = new File("src/main/assets/vn_address.json");
        String json = new String(Files.readAllBytes(asset.toPath()), StandardCharsets.UTF_8);
        VnAddressBook book = VnAddressBook.parse(json);
        assertEquals(34, book.provinces().size());
        assertEquals("TP. Hồ Chí Minh", book.provinces().get(0));
        for (String province : book.provinces()) {
            assertTrue(province, !book.wardsOf(province).isEmpty());
        }
    }
}
