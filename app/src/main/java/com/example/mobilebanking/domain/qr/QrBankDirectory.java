package com.example.mobilebanking.domain.qr;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Đổi mã BIN trong VietQR sang mã ngân hàng trong app (banks/{bankCode}). MAV Bank dùng BIN mô phỏng. */
public final class QrBankDirectory {

    /** BIN mô phỏng cho MAV Bank (không phải BIN thật của NAPAS). */
    public static final String MAV_BIN = "970999";

    private static final Map<String, String> CODE_BY_BIN = new HashMap<>();

    static {
        CODE_BY_BIN.put(MAV_BIN, "MAV");
        CODE_BY_BIN.put("970436", "VCB");
        CODE_BY_BIN.put("970415", "CTG");
        CODE_BY_BIN.put("970418", "BIDV");
        CODE_BY_BIN.put("970407", "TCB");
        CODE_BY_BIN.put("970422", "MB");
        CODE_BY_BIN.put("970416", "ACB");
        CODE_BY_BIN.put("970423", "TPB");
        CODE_BY_BIN.put("970432", "VPB");
    }

    private QrBankDirectory() {
    }

    /** Mã ngân hàng trong app, null nếu BIN chưa hỗ trợ. */
    @Nullable
    public static String bankCodeOf(@NonNull String bin) {
        return CODE_BY_BIN.get(bin);
    }
}
