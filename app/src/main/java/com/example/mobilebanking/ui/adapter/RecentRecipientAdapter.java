package com.example.mobilebanking.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.databinding.ItemRecentRecipientBinding;
import com.example.mobilebanking.domain.model.Recipient;

/** Dải avatar người nhận gần đây (nằm ngang): vòng tròn chữ cái đầu và tên gọi ngắn. */
public class RecentRecipientAdapter extends ListAdapter<Recipient, RecentRecipientAdapter.ViewHolder> {

    private final RecipientAdapter.OnRecipientClickListener listener;

    public RecentRecipientAdapter(@NonNull RecipientAdapter.OnRecipientClickListener listener) {
        super(RecipientAdapter.DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemRecentRecipientBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemRecentRecipientBinding binding;

        ViewHolder(@NonNull ItemRecentRecipientBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Recipient recipient, @NonNull RecipientAdapter.OnRecipientClickListener listener) {
            String name = recipient.getName().trim();
            binding.tvInitial.setText(recipient.getInitial());
            binding.tvName.setText(name.substring(name.lastIndexOf(' ') + 1));
            binding.getRoot().setOnClickListener(v -> listener.onRecipientClick(recipient));
        }
    }
}
