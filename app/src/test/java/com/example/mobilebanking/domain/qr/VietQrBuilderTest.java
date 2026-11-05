package com.example.mobilebanking.domain.qr;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VietQrBuilderTest {

    @Test
    public void roundTrip_accountOnly() {
        String qr = VietQrBuilder.build(QrBankDirectory.MAV_BIN, "8899001234", 0, "");
        QrPayload payload = VietQrParser.parse(qr);
        assertNotNull(payload);
        assertEquals(QrBankDirectory.MAV_BIN, payload.getBin());
        assertEquals("8899001234", payload.getAccountNumber());
        assertEquals(0, payload.getAmount());
        assertEquals("", payload.getNote());
    }

    @Test
    public void roundTrip_withAmountAndNote() {
        String qr = VietQrBuilder.build(QrBankDirectory.MAV_BIN, "3344345334", 250_000, "Tra tien an trua");
        QrPayload payload = VietQrParser.parse(qr);
        assertNotNull(payload);
        assertEquals(250_000, payload.getAmount());
        assertEquals("Tra tien an trua", payload.getNote());
    }

    @Test
    public void longNoteIsCutAndCrcStaysValid() {
        String qr = VietQrBuilder.build(QrBankDirectory.MAV_BIN, "3344345334", 0, "x".repeat(60));
        QrPayload payload = VietQrParser.parse(qr);
        assertNotNull(payload);
        assertEquals(25, payload.getNote().length());
        assertTrue(qr.endsWith(VietQrParser.crc16(qr.substring(0, qr.length() - 4))));
    }
}
