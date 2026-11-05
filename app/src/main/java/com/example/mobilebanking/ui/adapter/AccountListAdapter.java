package com.example.mobilebanking.ui.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.databinding.ItemAccountListBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.rules.InterestCalculator;

import java.time.LocalDate;

/**
 * Danh sách tài khoản dạng thẻ (Figma V3: Danh sách tài khoản): tên và nhãn loại, số tài khoản, số dư lớn và dòng phụ
 * theo loại (số dư khả dụng, lãi suất kèm lãi mỗi tháng, hoặc số phải trả mỗi kỳ). Chạm cả thẻ để xem chi tiết.
 */
public class AccountListAdapter extends ListAdapter<Account, AccountListAdapter.ViewHolder> {

    public interface OnAccountClickListener {
        void onAccountClick(@NonNull Account account);
    }

    private static final DiffUtil.ItemCallback<Account> DIFF = new DiffUtil.ItemCallback<Account>() {
        @Override
        public boolean areItemsTheSame(@NonNull Account oldItem, @NonNull Account newItem) {
            return oldItem.getNumber().equals(newItem.getNumber());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Account oldItem, @NonNull Account newItem) {
            return oldItem.getBalance() == newItem.getBalance() && oldItem.getName().equals(newItem.getName());
        }
    };

    private final OnAccountClickListener listener;

    public AccountListAdapter(@NonNull OnAccountClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemAccountListBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemAccountListBinding binding;

        ViewHolder(@NonNull ItemAccountListBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Account account, @NonNull OnAccountClickListener listener) {
            Context context = binding.getRoot().getContext();
            String name;
            String note;
            int pillText;
            @DrawableRes int pillBackground;
            @ColorRes int pillColor;
            switch (account.getType()) {
                case SAVING:
                    Integer term = account.getTermMonths();
                    name = term == null ? account.getName()
                            : context.getString(R.string.account_type_saving_term, term);
                    note = savingNote(context, account);
                    pillText = R.string.officer_account_type_saving;
                    pillBackground = R.drawable.bg_pill_success;
                    pillColor = R.color.mav_state_success;
                    break;
                case MORTGAGE:
                    name = account.getName();
                    Long due = account.getNextDueAmount();
                    note = due == null ? context.getString(R.string.account_balance_outstanding)
                            : context.getString(R.string.accounts_loan_due_each_period, Money.format(due));
                    pillText = R.string.accounts_pill_mortgage;
                    pillBackground = R.drawable.bg_pill_warning;
                    pillColor = R.color.mav_state_warning;
                    break;
                default:
                    name = account.getName();
                    note = context.getString(R.string.account_balance_available);
                    pillText = R.string.officer_account_type_checking;
                    pillBackground = R.drawable.bg_pill_brand;
                    pillColor = R.color.mav_text_brand;
                    break;
            }
            binding.tvAccountName.setText(name);
            binding.tvAccountNumber.setText(account.getFormattedNumber());
            binding.tvAccountBalance.setText(Money.format(account.getBalance()));
            binding.tvAccountNote.setText(note);
            binding.tvAccountPill.setText(pillText);
            binding.tvAccountPill.setBackgroundResource(pillBackground);
            binding.tvAccountPill.setTextColor(context.getColor(pillColor));
            binding.getRoot().setOnClickListener(v -> listener.onAccountClick(account));
        }

        /** "Lãi 5,5%/năm · ≈ 458.333 ₫/tháng". */
        private static String savingNote(@NonNull Context context, @NonNull Account account) {
            Double rate = account.getAnnualRatePercent();
            if (rate == null) {
                return context.getString(R.string.account_balance_principal);
            }
            String rateText = context.getString(R.string.account_row_saving_rate, AccountAdapter.formatRate(rate));
            LocalDate start = account.getSavingStartDate();
            Integer term = account.getTermMonths();
            if (start == null || term == null || term <= 0) {
                return rateText;
            }
            long monthly = InterestCalculator.estimatedPerMonth(account.getSavingPrincipal(), rate, start, term);
            return context.getString(R.string.accounts_saving_rate_monthly, rateText, Money.format(monthly));
        }
    }
}
