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
import com.example.mobilebanking.databinding.ItemAccountCardBinding;
import com.example.mobilebanking.databinding.ItemAccountListBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.rules.InterestCalculator;

import java.time.LocalDate;

/**
 * Danh sách tài khoản dạng thẻ (Figma V3: Danh sách tài khoản): tên và nhãn loại, số tài khoản, số dư lớn và dòng phụ
 * theo loại (số dư khả dụng, lãi suất kèm lãi mỗi tháng, hoặc số phải trả mỗi kỳ). Chạm cả thẻ để xem chi tiết.
 */
public class AccountListAdapter extends ListAdapter<Account, RecyclerView.ViewHolder> {

    public interface OnAccountClickListener {
        void onAccountClick(@NonNull Account account);
    }

    /** Ba thao tác trên thẻ tài khoản thanh toán: sao chép số, xem lịch sử, xem chi tiết. */
    public interface CheckingActions {
        void onCopy(@NonNull Account account);

        void onHistory(@NonNull Account account);

        void onDetail(@NonNull Account account);
    }

    private static final int TYPE_LIST = 0;
    private static final int TYPE_CHECKING = 1;

    private static final DiffUtil.ItemCallback<Account> DIFF = new DiffUtil.ItemCallback<Account>() {
        @Override
        public boolean areItemsTheSame(@NonNull Account oldItem, @NonNull Account newItem) {
            return oldItem.getNumber().equals(newItem.getNumber());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Account oldItem, @NonNull Account newItem) {
            return oldItem.getBalance() == newItem.getBalance() && oldItem.getName().equals(newItem.getName())
                    && oldItem.getStatus().equals(newItem.getStatus());
        }
    };

    private final OnAccountClickListener listener;
    @androidx.annotation.Nullable
    private final CheckingActions actions;

    public AccountListAdapter(@NonNull OnAccountClickListener listener) {
        this(listener, null);
    }

    /** {@code actions} khác null thì tài khoản thanh toán hiện dạng thẻ gradient có ba thao tác. */
    public AccountListAdapter(@NonNull OnAccountClickListener listener, @androidx.annotation.Nullable CheckingActions actions) {
        super(DIFF);
        this.listener = listener;
        this.actions = actions;
    }

    @Override
    public int getItemViewType(int position) {
        return actions != null && getItem(position).getType() == com.example.mobilebanking.domain.model.AccountType.CHECKING
                ? TYPE_CHECKING : TYPE_LIST;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_CHECKING) {
            return new CheckingViewHolder(ItemAccountCardBinding.inflate(inflater, parent, false));
        }
        return new ViewHolder(ItemAccountListBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof CheckingViewHolder && actions != null) {
            ((CheckingViewHolder) holder).bind(getItem(position), position == 0, listener, actions);
        } else {
            ((ViewHolder) holder).bind(getItem(position), listener);
        }
    }

    /** Thẻ tài khoản thanh toán: thẻ đầu tiên (tài khoản chính) tím đậm, các thẻ sau sáng. */
    static final class CheckingViewHolder extends RecyclerView.ViewHolder {
        private final ItemAccountCardBinding binding;

        CheckingViewHolder(@NonNull ItemAccountCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Account account, boolean primary, @NonNull OnAccountClickListener listener,
                  @NonNull CheckingActions actions) {
            Context context = binding.getRoot().getContext();
            int fg = context.getColor(primary ? R.color.mav_text_on_brand : R.color.mav_text_primary);
            int soft = context.getColor(primary ? R.color.mav_text_on_brand_muted : R.color.mav_text_secondary);
            int icon = context.getColor(primary ? R.color.mav_text_on_brand : R.color.mav_icon_brand);
            binding.cardRoot.setBackgroundResource(primary ? R.drawable.bg_account_card_primary
                    : R.drawable.bg_account_card_light);
            binding.dash.setBackgroundResource(primary ? R.drawable.bg_dash_on_dark : R.drawable.bg_dash_on_light);
            int circle = primary ? R.drawable.bg_circle_glass : R.drawable.bg_circle_brand_tint;
            binding.btnCopy.setBackgroundResource(circle);
            binding.circleHistory.setBackgroundResource(circle);
            binding.circleDetail.setBackgroundResource(circle);
            binding.tvNumber.setText(account.getFormattedNumber());
            binding.tvNumber.setTextColor(soft);
            binding.tvBalance.setText(Money.format(account.getBalance()));
            binding.tvBalance.setTextColor(fg);
            binding.tvHistory.setTextColor(fg);
            binding.tvDetail.setTextColor(fg);
            for (android.widget.ImageView view : new android.widget.ImageView[]{binding.ivCopy, binding.ivHistory,
                    binding.ivDetail}) {
                androidx.core.widget.ImageViewCompat.setImageTintList(view,
                        android.content.res.ColorStateList.valueOf(icon));
            }
            boolean inactive = account.getStatus() != com.example.mobilebanking.domain.model.AccountStatus.ACTIVE;
            binding.tvStatus.setVisibility(inactive ? android.view.View.VISIBLE : android.view.View.GONE);
            if (inactive) {
                boolean closed = account.getStatus() == com.example.mobilebanking.domain.model.AccountStatus.CLOSED;
                binding.tvStatus.setText(closed ? R.string.accounts_status_closed : R.string.accounts_status_frozen);
                binding.tvStatus.setBackgroundResource(closed ? R.drawable.bg_pill_muted : R.drawable.bg_pill_danger);
                binding.tvStatus.setTextColor(context.getColor(closed ? R.color.mav_text_secondary
                        : R.color.mav_state_danger));
            }
            binding.getRoot().setOnClickListener(v -> listener.onAccountClick(account));
            binding.btnCopy.setOnClickListener(v -> actions.onCopy(account));
            binding.btnHistory.setOnClickListener(v -> actions.onHistory(account));
            binding.btnDetail.setOnClickListener(v -> actions.onDetail(account));
        }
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
