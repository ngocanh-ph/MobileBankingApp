package com.example.mobilebanking.feature.map;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ItemRouteStepBinding;

import java.util.ArrayList;
import java.util.List;

/** Các bước chỉ dẫn; bước cuối (đích đến) dùng icon ghim, các bước khác dùng mũi tên (Figma: Chỉ đường đi bộ). */
class RouteStepAdapter extends RecyclerView.Adapter<RouteStepAdapter.Holder> {

    private final List<String> steps = new ArrayList<>();

    void submit(@NonNull List<String> items) {
        steps.clear();
        steps.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemRouteStepBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.binding.tvStep.setText(steps.get(position));
        holder.binding.ivStep.setImageResource(position == steps.size() - 1
                ? R.drawable.ic_map_pin : R.drawable.ic_chevron_right);
    }

    @Override
    public int getItemCount() {
        return steps.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemRouteStepBinding binding;

        Holder(@NonNull ItemRouteStepBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
