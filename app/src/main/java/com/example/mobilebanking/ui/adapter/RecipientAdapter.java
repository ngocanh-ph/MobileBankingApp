package com.example.mobilebanking.ui.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ItemRecipientBinding;
import com.example.mobilebanking.domain.model.Recipient;

/** Danh sách người nhận (danh bạ / gần đây): avatar chữ cái đầu, tên, "số tài khoản · ngân hàng", mũi tên. */
public class RecipientAdapter extends ListAdapter<Recipient, RecipientAdapter.ViewHolder> {

    public interface OnRecipientClickListener {
        void onRecipientClick(@NonNull Recipient recipient);
    }

    static final DiffUtil.ItemCallback<Recipient> DIFF = new DiffUtil.ItemCallback<Recipient>() {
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

    private final OnRecipientClickListener listener;

    public RecipientAdapter(@NonNull OnRecipientClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemRecipientBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemRecipientBinding binding;

        ViewHolder(@NonNull ItemRecipientBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Recipient recipient, @NonNull OnRecipientClickListener listener) {
            Context context = binding.getRoot().getContext();
            binding.tvInitial.setText(recipient.getInitial());
            binding.tvName.setText(recipient.getName());
            binding.tvSubtitle.setText(context.getString(R.string.recipient_row_subtitle,
                    recipient.getFormattedNumber(), recipient.getBankName()));
            binding.getRoot().setOnClickListener(v -> listener.onRecipientClick(recipient));
        }
    }
}
