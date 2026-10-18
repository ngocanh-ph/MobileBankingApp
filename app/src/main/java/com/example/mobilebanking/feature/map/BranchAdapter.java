package com.example.mobilebanking.feature.map;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.databinding.ItemBranchBinding;
import com.example.mobilebanking.domain.map.BranchDistance;
import com.example.mobilebanking.domain.map.RouteFormat;

import java.util.function.Consumer;

/** Danh sách các điểm giao dịch gần bạn (không gồm điểm đang chọn), kèm khoảng cách. */
class BranchAdapter extends ListAdapter<BranchDistance, BranchAdapter.Holder> {

    private final Consumer<BranchDistance> onClick;

    BranchAdapter(@NonNull Consumer<BranchDistance> onClick) {
        super(new DiffUtil.ItemCallback<BranchDistance>() {
            @Override
            public boolean areItemsTheSame(@NonNull BranchDistance a, @NonNull BranchDistance b) {
                return a.getBranch().getId().equals(b.getBranch().getId());
            }

            @Override
            public boolean areContentsTheSame(@NonNull BranchDistance a, @NonNull BranchDistance b) {
                return a.getMeters() == b.getMeters();
            }
        });
        this.onClick = onClick;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemBranchBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        BranchDistance item = getItem(position);
        holder.binding.tvName.setText(item.getBranch().getName());
        holder.binding.tvDistance.setText(RouteFormat.distance(item.getMeters()));
        holder.binding.getRoot().setOnClickListener(v -> onClick.accept(item));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemBranchBinding binding;

        Holder(@NonNull ItemBranchBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
