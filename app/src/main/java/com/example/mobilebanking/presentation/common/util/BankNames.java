package com.example.mobilebanking.presentation.common.util;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.account.Bank;

/**
 * Tên pháp lý rút gọn hiện dưới tên ngân hàng ("NHTMCP Á Châu"). Ưu tiên fullName trong banks/{mã}; chưa có thì dùng tên
 * có sẵn trong app cho các ngân hàng có logo riêng (ACB, TPBank, VPBank), nên danh sách đủ chữ dù dữ liệu thiếu.
 */
public final class BankNames {

    private BankNames() {
    }

    @NonNull
    public static String fullNameOf(@NonNull Context context, @NonNull Bank bank) {
        if (!bank.getFullName().isEmpty()) {
            return bank.getFullName();
        }
        switch (bank.getCode()) {
            case "ACB":
                return context.getString(R.string.bank_full_name_acb);
            case "TPB":
                return context.getString(R.string.bank_full_name_tpb);
            case "VPB":
                return context.getString(R.string.bank_full_name_vpb);
            default:
                return "";
        }
    }
}
