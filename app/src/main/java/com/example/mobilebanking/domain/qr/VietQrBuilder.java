package com.example.mobilebanking.domain.qr;

import androidx.annotation.NonNull;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Dựng chuỗi VietQR (EMVCo, chuyển nhanh NAPAS 247) cho một tài khoản nhận tiền (màn Nhận tiền).
 * Mã tĩnh (tag 01 = 11), có thể kèm số tiền và nội dung; CRC16 ở cuối. Thuần Java, test được bằng JUnit.
 */
public final class VietQrBuilder {

    private static final String NAPAS_GUID = "A000000727";
    private static final String SERVICE_ACCOUNT = "QRIBFTTA";
    private static final int MAX_NOTE_LENGTH = 25;

    private VietQrBuilder() {
    }

    /**
     * @param bin    BIN ngân hàng nhận (MAV Bank dùng {@link QrBankDirectory#MAV_BIN})
     * @param number số tài khoản nhận (chỉ chữ số)
     * @param amount số tiền (VND); 0 hoặc âm nghĩa là để người chuyển tự nhập
     * @param note   nội dung chuyển khoản (có thể rỗng; cắt còn tối đa 25 ký tự theo chuẩn)
     */
    @NonNull
    public static String build(@NonNull String bin, @NonNull String number, long amount, @NonNull String note) {
        String beneficiary = tlv("00", bin) + tlv("01", number);
        String merchant = tlv("00", NAPAS_GUID) + tlv("01", beneficiary) + tlv("02", SERVICE_ACCOUNT);
        StringBuilder out = new StringBuilder();
        out.append(tlv("00", "01"));
        out.append(tlv("01", "11"));
        out.append(tlv("38", merchant));
        out.append(tlv("53", "704"));
        if (amount > 0) {
            out.append(tlv("54", Long.toString(amount)));
        }
        out.append(tlv("58", "VN"));
        String cleanNote = note.trim();
        if (!cleanNote.isEmpty()) {
            String cut = cleanNote.length() > MAX_NOTE_LENGTH ? cleanNote.substring(0, MAX_NOTE_LENGTH) : cleanNote;
            out.append(tlv("62", tlv("08", cut)));
        }
        out.append("6304");
        return out + crc16(out.toString());
    }

    /** CRC16/CCITT-FALSE (poly 0x1021, khởi tạo 0xFFFF), 4 ký tự hex viết hoa, tính trên chuỗi đã gồm "6304". */
    @NonNull
    static String crc16(@NonNull String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return String.format(Locale.ROOT, "%04X", crc);
    }

    private static String tlv(String id, String value) {
        return id + String.format(Locale.ROOT, "%02d", value.length()) + value;
    }
}
