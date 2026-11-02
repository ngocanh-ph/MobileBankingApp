package com.example.mobilebanking.presentation.banking.account;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.databinding.ItemAccountBinding;
import com.example.mobilebanking.domain.model.banking.Account;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Danh sách tài khoản: icon theo loại, tên và số/lãi/kỳ tới ở trái, số tiền ở phải (Figma: Danh sách tài khoản). */
public class AccountAdapter extends ListAdapter<Account, AccountAdapter.ViewHolder> {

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

    public AccountAdapter(@NonNull OnAccountClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemAccountBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    /** "5,2" (dấu phẩy thập phân kiểu Việt Nam), bỏ phần lẻ .0. */
    @NonNull
    public static String formatRate(double percent) {
        DecimalFormat format = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(new Locale("vi", "VN")));
        return format.format(percent);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemAccountBinding binding;

        ViewHolder(@NonNull ItemAccountBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Account account, @NonNull OnAccountClickListener listener) {
            Context context = binding.getRoot().getContext();
            binding.tvName.setText(account.getName());
            binding.tvAmount.setText(Money.format(account.getBalance()));
            @DrawableRes int icon;
            @DrawableRes int tileBg;
            int tint;
            switch (account.getType()) {
                case SAVING:
                    icon = R.drawable.ic_trending_up;
                    tileBg = R.drawable.bg_icon_tile_success;
                    tint = R.color.mav_state_success;
                    Double rate = account.getAnnualRatePercent();
                    binding.tvSubtitle.setText(context.getString(R.string.account_row_saving_rate,
                            formatRate(rate == null ? 0 : rate)));
                    binding.tvAmountNote.setText(context.getString(R.string.account_row_saving_maturity,
                            account.getMaturityDate() == null ? "" : DateUtils.formatDate(account.getMaturityDate())));
                    break;
                case MORTGAGE:
                    icon = R.drawable.ic_building;
                    tileBg = R.drawable.bg_icon_tile_warning;
                    tint = R.color.mav_state_warning;
                    binding.tvSubtitle.setText(R.string.account_row_mortgage_principal);
                    binding.tvAmountNote.setText(context.getString(R.string.account_row_mortgage_next_due,
                            account.getNextDueDate() == null ? "" : DateUtils.formatDate(account.getNextDueDate())));
                    break;
                default:
                    icon = R.drawable.ic_wallet;
                    tileBg = R.drawable.bg_icon_tile_brand;
                    tint = R.color.mav_icon_brand;
                    binding.tvSubtitle.setText(account.getFormattedNumber());
                    binding.tvAmountNote.setText(R.string.account_row_available);
                    break;
            }
            binding.ivIcon.setImageResource(icon);
            binding.flIcon.setBackgroundResource(tileBg);
            ImageViewCompat.setImageTintList(binding.ivIcon, ContextCompat.getColorStateList(context, tint));
            binding.getRoot().setOnClickListener(v -> listener.onAccountClick(account));
        }
    }
}
