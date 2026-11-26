package com.example.mobilebanking.presentation.common.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.databinding.ItemBankBinding;
import com.example.mobilebanking.domain.model.account.Bank;
import com.example.mobilebanking.presentation.common.util.BankLogos;
import com.example.mobilebanking.presentation.common.util.BankNames;

/** Danh sách ngân hàng để chọn (Figma V3): mỗi ngân hàng một thẻ, logo tròn, tên và tên đầy đủ. */
public class BankAdapter extends ListAdapter<Bank, BankAdapter.ViewHolder> {

    public interface OnBankClickListener {
        void onBankClick(@NonNull Bank bank);
    }

    private static final DiffUtil.ItemCallback<Bank> DIFF = new DiffUtil.ItemCallback<Bank>() {
        @Override
        public boolean areItemsTheSame(@NonNull Bank oldItem, @NonNull Bank newItem) {
            return oldItem.getCode().equals(newItem.getCode());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Bank oldItem, @NonNull Bank newItem) {
            return oldItem.getName().equals(newItem.getName());
        }
    };

    private final OnBankClickListener listener;
    private String selectedCode;

    public BankAdapter(@NonNull OnBankClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    /** Đánh dấu ngân hàng đang được chọn (null = không có). */
    public void setSelectedCode(@Nullable String code) {
        selectedCode = code;
        notifyItemRangeChanged(0, getItemCount());
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemBankBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Bank bank = getItem(position);
        holder.bind(bank, bank.getCode().equals(selectedCode), listener);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemBankBinding binding;

        ViewHolder(@NonNull ItemBankBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Bank bank, boolean selected, @NonNull OnBankClickListener listener) {
            binding.ivLogo.setImageResource(BankLogos.of(bank.getCode()));
            binding.tvName.setText(bank.getName());
            binding.tvFullName.setText(BankNames.fullNameOf(binding.getRoot().getContext(), bank));
            binding.getRoot().setOnClickListener(v -> listener.onBankClick(bank));
        }
    }
}
