package com.example.mobilebanking.presentation.banking.account;

import com.example.mobilebanking.domain.model.banking.AccountType;
import android.content.Context;

import androidx.annotation.NonNull;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.presentation.common.component.AccountCardView;

/** Đổ dữ liệu Account vào AccountCardView; dùng chung cho Home và Chi tiết tài khoản. */
public final class AccountCardBinder {

    private AccountCardBinder() {
    }

    public static void bind(@NonNull AccountCardView card, @NonNull Account account) {
        Context context = card.getContext();
        int typeLabel;
        int balanceLabel;
        switch (account.getType()) {
            case SAVING:
                typeLabel = R.string.account_type_saving;
                balanceLabel = R.string.account_balance_principal;
                break;
            case MORTGAGE:
                typeLabel = R.string.account_type_mortgage;
                balanceLabel = R.string.account_balance_outstanding;
                break;
            default:
                typeLabel = R.string.account_type_checking;
                balanceLabel = R.string.account_balance_available;
                break;
        }
        Integer months = account.getTermMonths();
        card.setAccountType(account.getType() == com.example.mobilebanking.domain.model.banking.AccountType.SAVING
                && months != null ? context.getString(R.string.account_type_saving_term, months)
                : context.getString(typeLabel));
        card.setBalanceLabel(context.getString(balanceLabel));
        card.setBalance(Money.format(account.getBalance()));
        card.setAccountNumber(account.getFormattedNumber());
    }
}
