package com.example.mobilebanking.presentation.common.dialog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.DialogSourceAccountBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.List;
import java.util.function.Consumer;

/** Bottom sheet "Chọn tài khoản nguồn": tài khoản đang chọn có nền tô và dấu tick; chọn xong sheet tự đóng. */
public final class SourceAccountSheet {

    private SourceAccountSheet() {
    }

    public static void show(@NonNull Context context, @NonNull List<Account> accounts, @Nullable Account selected,
                            @NonNull Consumer<Account> onPicked) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogSourceAccountBinding binding = DialogSourceAccountBinding.inflate(LayoutInflater.from(context));
        dialog.setContentView(binding.getRoot());
        binding.btnSourceClose.setOnClickListener(v -> dialog.dismiss());
        binding.rvSource.setAdapter(new Adapter(accounts, selected == null ? null : selected.getNumber(), account -> {
            dialog.dismiss();
            onPicked.accept(account);
        }));
        dialog.show();
    }

    private static final class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        private final List<Account> accounts;
        private final String selectedNumber;
        private final Consumer<Account> onClick;

        Adapter(@NonNull List<Account> accounts, @Nullable String selectedNumber, @NonNull Consumer<Account> onClick) {
            this.accounts = accounts;
            this.selectedNumber = selectedNumber;
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_source_account_row, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Account account = accounts.get(position);
            boolean isSelected = account.getNumber().equals(selectedNumber);
            Context context = holder.itemView.getContext();
            holder.number.setText(account.getName());
            holder.balance.setText(context.getString(R.string.source_row_detail,
                    AccountNumberRule.format(account.getNumber()), Money.format(account.getBalance())));
            holder.check.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            holder.itemView.setBackgroundResource(isSelected ? R.drawable.bg_option_selected : R.drawable.bg_option_row);
            holder.itemView.setOnClickListener(v -> onClick.accept(account));
        }

        @Override
        public int getItemCount() {
            return accounts.size();
        }

        static final class Holder extends RecyclerView.ViewHolder {
            final TextView number;
            final TextView balance;
            final ImageView check;

            Holder(@NonNull View itemView) {
                super(itemView);
                number = itemView.findViewById(R.id.tvRowNumber);
                balance = itemView.findViewById(R.id.tvRowBalance);
                check = itemView.findViewById(R.id.ivRowCheck);
            }
        }
    }
}
