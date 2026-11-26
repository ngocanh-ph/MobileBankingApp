package com.example.mobilebanking.presentation.common.util;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

import com.example.mobilebanking.R;

/** Logo ngân hàng theo mã (Figma V3: Chọn ngân hàng). Mã lạ dùng biểu tượng ngân hàng chung. */
public final class BankLogos {

    private BankLogos() {
    }

    @DrawableRes
    public static int of(@NonNull String bankCode) {
        switch (bankCode) {
            case "MAV":
                return R.drawable.logo_mav;
            case "VCB":
                return R.drawable.img_bank_vcb;
            case "VNPAY":
                return R.drawable.img_bank_vnpay;
            case "BIDV":
                return R.drawable.img_bank_bidv;
            case "AGB":
                return R.drawable.img_bank_agribank;
            case "CTG":
                return R.drawable.img_bank_vietinbank;
            case "MB":
                return R.drawable.img_bank_mb;
            case "TCB":
                return R.drawable.img_bank_techcombank;
            case "ACB":
                return R.drawable.img_bank_acb;
            case "TPB":
                return R.drawable.img_bank_tpbank;
            case "VPB":
                return R.drawable.img_bank_vpbank;
            default:
                return R.drawable.ic_bank;
        }
    }
}
