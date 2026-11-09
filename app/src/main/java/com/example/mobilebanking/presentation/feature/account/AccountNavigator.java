package com.example.mobilebanking.presentation.feature.account;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.account.Account;

/** Mở màn chi tiết đúng loại: thanh toán, tiết kiệm hoặc khoản vay. */
public final class AccountNavigator {

    private AccountNavigator() {
    }

    public static void open(@NonNull Fragment from, @NonNull Account account) {
        Bundle args = new Bundle();
        args.putString("accountNumber", account.getNumber());
        switch (account.getType()) {
            case SAVING:
                NavHostFragment.findNavController(from).navigate(R.id.saving_graph, args);
                break;
            case MORTGAGE:
                NavHostFragment.findNavController(from).navigate(R.id.loan_graph, args);
                break;
            default:
                // accountDetailFragment nằm trong tab_accounts: từ Home phải đi qua deep link nội bộ
                NavHostFragment.findNavController(from).navigate(
                        android.net.Uri.parse("mavbank://account/" + account.getNumber()));
                break;
        }
    }
}
