package com.example.mobilebanking.ui.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.databinding.ItemInstallmentBinding;
import com.example.mobilebanking.domain.model.Installment;

/** Bảng lịch trả nợ: mỗi dòng một kỳ gồm ngày đến hạn, gốc, lãi, tổng phải trả và dư nợ còn lại. */
public class InstallmentAdapter extends ListAdapter<Installment, InstallmentAdapter.ViewHolder> {

    private static final DiffUtil.ItemCallback<Installment> DIFF = new DiffUtil.ItemCallback<Installment>() {
        @Override
        public boolean areItemsTheSame(@NonNull Installment oldItem, @NonNull Installment newItem) {
            return oldItem.getNo() == newItem.getNo();
        }

        @Override
        public boolean areContentsTheSame(@NonNull Installment oldItem, @NonNull Installment newItem) {
            return oldItem.getDueDate().equals(newItem.getDueDate())
                    && oldItem.getPrincipalPart() == newItem.getPrincipalPart()
                    && oldItem.getInterestPart() == newItem.getInterestPart()
                    && oldItem.getBalanceAfter() == newItem.getBalanceAfter();
        }
    };

    public InstallmentAdapter() {
        super(DIFF);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemInstallmentBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemInstallmentBinding binding;

        ViewHolder(@NonNull ItemInstallmentBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Installment item) {
            Context context = binding.getRoot().getContext();
            binding.tvTitle.setText(context.getString(R.string.schedule_item_title, item.getNo(),
                    DateUtils.formatDate(item.getDueDate())));
            binding.tvParts.setText(context.getString(R.string.schedule_item_parts,
                    Money.format(item.getPrincipalPart()), Money.format(item.getInterestPart())));
            binding.tvTotal.setText(Money.format(item.getTotal()));
            binding.tvBalance.setText(context.getString(R.string.schedule_item_balance,
                    Money.format(item.getBalanceAfter())));
        }
    }
}
