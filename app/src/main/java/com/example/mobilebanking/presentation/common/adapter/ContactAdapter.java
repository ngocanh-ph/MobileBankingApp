package com.example.mobilebanking.presentation.common.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.databinding.ItemContactBinding;
import com.example.mobilebanking.domain.model.account.Recipient;

/** Danh bạ thụ hưởng (Figma V3): chữ cái đầu, tên người nhận, "Ngân hàng · số tài khoản". Chạm một dòng để chọn. */
public class ContactAdapter extends ListAdapter<Recipient, ContactAdapter.ViewHolder> {

    public interface OnContactClickListener {
        void onContactClick(@NonNull Recipient recipient);
    }

    private static final DiffUtil.ItemCallback<Recipient> DIFF = new DiffUtil.ItemCallback<Recipient>() {
        @Override
        public boolean areItemsTheSame(@NonNull Recipient oldItem, @NonNull Recipient newItem) {
            return oldItem.getBankCode().equals(newItem.getBankCode())
                    && oldItem.getAccountNumber().equals(newItem.getAccountNumber());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Recipient oldItem, @NonNull Recipient newItem) {
            return oldItem.getName().equals(newItem.getName()) && oldItem.getBankName().equals(newItem.getBankName());
        }
    };

    private final OnContactClickListener listener;

    public ContactAdapter(@NonNull OnContactClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemContactBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Recipient recipient = getItem(position);
        holder.binding.tvContactInitial.setText(recipient.getInitial());
        holder.binding.tvContactName.setText(recipient.getName());
        holder.binding.tvContactSub.setText(recipient.getBankName() + " · " + recipient.getFormattedNumber());
        holder.binding.getRoot().setOnClickListener(v -> listener.onContactClick(recipient));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemContactBinding binding;

        ViewHolder(@NonNull ItemContactBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
