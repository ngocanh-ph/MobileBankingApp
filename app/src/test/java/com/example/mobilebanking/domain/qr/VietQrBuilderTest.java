package com.example.mobilebanking.domain.qr;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VietQrBuilderTest {

    private static String tlv(String id, String value) {
        return id + String.format("%02d", value.length()) + value;
    }

    /** Thân mã VietQR dựng độc lập với lớp được test (bỏ CRC). */
    private static String body(String bin, String account, String amount, String note) {
        String beneficiary = tlv("00", bin) + tlv("01", account);
        String merchant = tlv("00", "A000000727") + tlv("01", beneficiary) + tlv("02", "QRIBFTTA");
        StringBuilder sb = new StringBuilder();
        sb.append(tlv("00", "01")).append(tlv("01", "11")).append(tlv("38", merchant)).append(tlv("53", "704"));
        if (amount != null) {
            sb.append(tlv("54", amount));
        }
        sb.append(tlv("58", "VN"));
        if (note != null) {
            sb.append(tlv("62", tlv("08", note)));
        }
        return sb.append("6304").toString();
    }

    @Test
    public void crc16_matchesTheStandardCheckValue() {
        // CRC16/CCITT-FALSE của "123456789" là 0x29B1
        assertEquals("29B1", VietQrBuilder.crc16("123456789"));
    }

    @Test
    public void accountOnly_hasNoAmountAndNote() {
        String b = body(QrBankDirectory.MAV_BIN, "8899001234", null, null);
        assertEquals(b + VietQrBuilder.crc16(b), VietQrBuilder.build(QrBankDirectory.MAV_BIN, "8899001234", 0, ""));
    }

    @Test
    public void withAmountAndNote() {
        String b = body(QrBankDirectory.MAV_BIN, "3344345334", "250000", "Tra tien an trua");
        assertEquals(b + VietQrBuilder.crc16(b),
                VietQrBuilder.build(QrBankDirectory.MAV_BIN, "3344345334", 250_000, "Tra tien an trua"));
    }

    @Test
    public void longNoteIsCutTo25Chars_andCrcStaysValid() {
        String qr = VietQrBuilder.build(QrBankDirectory.MAV_BIN, "3344345334", 0, "x".repeat(60));
        String b = body(QrBankDirectory.MAV_BIN, "3344345334", null, "x".repeat(25));
        assertEquals(b + VietQrBuilder.crc16(b), qr);
        assertTrue(qr.endsWith(VietQrBuilder.crc16(qr.substring(0, qr.length() - 4))));
    }
}
