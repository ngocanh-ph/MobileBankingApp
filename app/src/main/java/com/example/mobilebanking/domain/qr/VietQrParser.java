package com.example.mobilebanking.domain.qr;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Đọc mã VietQR (EMVCo, thông tin chuyển nhanh NAPAS 247): kiểm tra CRC16, lấy tài khoản thụ hưởng ở tag 38
 * (GUID A000000727, BIN + số tài khoản), số tiền ở tag 54 và nội dung ở tag 62 / sub 08. Mã khác chuẩn (ví dụ QR
 * thương nhân không có tài khoản ngân hàng) trả về null.
 */
public final class VietQrParser {

    private static final String NAPAS_GUID = "A000000727";

    private VietQrParser() {
    }

    /** Vì sao một chuỗi QR không phải VietQR hợp lệ (để báo đúng cho khách thay vì một câu chung). */
    public enum Problem {
        /** Không phải mã EMVCo (ví dụ đường dẫn, văn bản thường). */
        NOT_EMV,
        /** Là mã EMVCo nhưng sai mã kiểm tra CRC: thường do quét mờ hoặc mã bị sửa. */
        BAD_CRC,
        /** Mã EMVCo hợp lệ nhưng không có tài khoản ngân hàng nhận tiền (ví dụ QR thương nhân VNPAY-QR). */
        NO_BANK_ACCOUNT
    }

    /** null nếu {@code raw} là VietQR hợp lệ; ngược lại là lý do không hợp lệ. */
    @Nullable
    public static Problem diagnose(@Nullable String raw) {
        if (parse(raw) != null) {
            return null;
        }
        String text = raw == null ? "" : raw.trim();
        if (!text.startsWith("000201") || text.length() < 8
                || !text.substring(text.length() - 8).startsWith("6304")) {
            return Problem.NOT_EMV;
        }
        String body = text.substring(0, text.length() - 4);
        if (!crc16(body).equalsIgnoreCase(text.substring(text.length() - 4))) {
            return Problem.BAD_CRC;
        }
        return Problem.NO_BANK_ACCOUNT;
    }

    @Nullable
    public static QrPayload parse(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.length() < 8 || !text.substring(text.length() - 8).startsWith("6304")) {
            return null;
        }
        String body = text.substring(0, text.length() - 4);
        String crc = text.substring(text.length() - 4);
        if (!crc16(body).equalsIgnoreCase(crc)) {
            return null;
        }
        Map<String, String> root = tlv(text);
        if (root == null) {
            return null;
        }
        String merchant = root.get("38");
        Map<String, String> account = merchant == null ? null : tlv(merchant);
        if (account == null || !NAPAS_GUID.equals(account.get("00")) || account.get("01") == null) {
            return null;
        }
        Map<String, String> beneficiary = tlv(account.get("01"));
        if (beneficiary == null) {
            return null;
        }
        String bin = beneficiary.get("00");
        String number = beneficiary.get("01");
        if (bin == null || number == null || number.isEmpty()) {
            return null;
        }
        long amount = 0;
        String amountText = root.get("54");
        if (amountText != null) {
            int dot = amountText.indexOf('.');
            String digits = dot >= 0 ? amountText.substring(0, dot) : amountText;
            try {
                amount = Long.parseLong(digits);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        String note = "";
        String additional = root.get("62");
        if (additional != null) {
            Map<String, String> sub = tlv(additional);
            if (sub != null && sub.get("08") != null) {
                note = sub.get("08");
            }
        }
        return new QrPayload(bin, number, amount, note);
    }

    /** CRC16/CCITT-FALSE (poly 0x1021, khởi tạo 0xFFFF), 4 ký tự hex viết hoa, tính trên chuỗi đã gồm "6304". */
    @NonNull
    public static String crc16(@NonNull String data) {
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

    /** Tách chuỗi TLV (id 2 ký tự, độ dài 2 chữ số, giá trị); null nếu sai khuôn dạng. */
    @Nullable
    private static Map<String, String> tlv(@NonNull String data) {
        Map<String, String> result = new LinkedHashMap<>();
        int i = 0;
        while (i < data.length()) {
            if (i + 4 > data.length()) {
                return null;
            }
            String id = data.substring(i, i + 2);
            int length;
            try {
                length = Integer.parseInt(data.substring(i + 2, i + 4));
            } catch (NumberFormatException e) {
                return null;
            }
            int start = i + 4;
            if (start + length > data.length()) {
                return null;
            }
            result.put(id, data.substring(start, start + length));
            i = start + length;
        }
        return result;
    }
}
