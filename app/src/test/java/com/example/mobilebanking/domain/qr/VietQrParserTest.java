package com.example.mobilebanking.domain.qr;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class VietQrParserTest {

    private static String tlv(String id, String value) {
        return id + String.format("%02d", value.length()) + value;
    }

    private static String qr(String bin, String account, String amount, String note) {
        String beneficiary = tlv("00", bin) + tlv("01", account);
        String merchant = tlv("00", "A000000727") + tlv("01", beneficiary) + tlv("02", "QRIBFTTA");
        StringBuilder sb = new StringBuilder();
        sb.append(tlv("00", "01")).append(tlv("01", "12")).append(tlv("38", merchant)).append(tlv("53", "704"));
        if (amount != null) {
            sb.append(tlv("54", amount));
        }
        sb.append(tlv("58", "VN"));
        if (note != null) {
            sb.append(tlv("62", tlv("08", note)));
        }
        sb.append("6304");
        return sb + VietQrParser.crc16(sb.toString());
    }

    @Test
    public void parsesAccountAmountAndNote() {
        QrPayload p = VietQrParser.parse(qr("970436", "007100123456", "85000", "Tien ca phe"));
        assertNotNull(p);
        assertEquals("970436", p.getBin());
        assertEquals("007100123456", p.getAccountNumber());
        assertEquals(85_000L, p.getAmount());
        assertEquals("Tien ca phe", p.getNote());
    }

    @Test
    public void amountAndNoteAreOptional() {
        QrPayload p = VietQrParser.parse(qr("970422", "0123456789", null, null));
        assertNotNull(p);
        assertEquals(0L, p.getAmount());
        assertEquals("", p.getNote());
    }

    @Test
    public void rejectsWrongCrc() {
        String good = qr("970436", "007100123456", "85000", null);
        String bad = good.substring(0, good.length() - 1) + (good.endsWith("0") ? "1" : "0");
        assertNull(VietQrParser.parse(bad));
    }

    @Test
    public void diagnose_tellsWhyACodeIsRejected() {
        assertNull(VietQrParser.diagnose(qr("970436", "007100123456", "85000", null)));
        assertEquals(VietQrParser.Problem.NOT_EMV, VietQrParser.diagnose("https://example.com"));
        assertEquals(VietQrParser.Problem.NOT_EMV, VietQrParser.diagnose(null));
        String good = qr("970436", "007100123456", "85000", null);
        String bad = good.substring(0, good.length() - 1) + (good.endsWith("0") ? "1" : "0");
        assertEquals(VietQrParser.Problem.BAD_CRC, VietQrParser.diagnose(bad));
        // QR thương nhân hợp lệ (CRC đúng) nhưng không có tag 38 của NAPAS
        StringBuilder merchantOnly = new StringBuilder();
        merchantOnly.append(tlv("00", "01")).append(tlv("01", "11"))
                .append(tlv("26", tlv("00", "A000000775") + tlv("01", "MERCHANT1")))
                .append(tlv("53", "704")).append(tlv("58", "VN")).append("6304");
        String vnpayLike = merchantOnly + VietQrParser.crc16(merchantOnly.toString());
        assertEquals(VietQrParser.Problem.NO_BANK_ACCOUNT, VietQrParser.diagnose(vnpayLike));
    }

    @Test
    public void rejectsNonVietQr() {
        assertNull(VietQrParser.parse("https://example.com"));
        assertNull(VietQrParser.parse(null));
    }

    @Test
    public void mapsKnownBin() {
        assertEquals("VCB", QrBankDirectory.bankCodeOf("970436"));
        assertNull(QrBankDirectory.bankCodeOf("000000"));
    }
}
