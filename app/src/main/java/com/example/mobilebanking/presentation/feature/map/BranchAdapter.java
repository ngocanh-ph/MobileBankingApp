package com.example.mobilebanking.presentation.feature.map;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ItemBranchBinding;
import com.example.mobilebanking.domain.model.branch.Branch;
import com.example.mobilebanking.domain.service.map.BranchDistance;
import com.example.mobilebanking.domain.service.map.RouteFormat;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/** Danh sách điểm giao dịch gần bạn (Figma V3), điểm đang chọn viền tím; mỗi dòng: tên, địa chỉ · giờ mở, khoảng cách. */
class BranchAdapter extends ListAdapter<BranchDistance, BranchAdapter.Holder> {

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    private final Consumer<BranchDistance> onClick;
    private String selectedId;
    private LocalTime now = LocalTime.now();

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

    void setSelection(@Nullable String id, @NonNull LocalTime time) {
        selectedId = id;
        now = time;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemBranchBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        BranchDistance item = getItem(position);
        Branch branch = item.getBranch();
        Context context = holder.binding.getRoot().getContext();
        holder.binding.tvName.setText(branch.getName());
        boolean open = branch.isOpenAt(now);
        holder.binding.tvAddress.setText(branch.getAddress());
        holder.binding.tvHours.setText(open
                ? context.getString(R.string.map_hours_open, branch.getClosesAt().format(HOUR))
                : context.getString(R.string.map_hours_closed, branch.getOpensAt().format(HOUR)));
        holder.binding.tvHours.setTextColor(context.getColor(
                open ? R.color.mav_state_success : R.color.mav_state_warning));
        holder.binding.tvDistance.setText(RouteFormat.distance(item.getMeters()));
        boolean selected = branch.getId().equals(selectedId);
        // Thẻ đang chọn viền tím đậm; còn lại viền xám mảnh
        holder.binding.cardBranch.setStrokeColor(context.getColor(
                selected ? R.color.mav_bg_brand : R.color.mav_border_default));
        holder.binding.cardBranch.setStrokeWidth(context.getResources().getDimensionPixelSize(
                selected ? R.dimen.mav_stroke_active : R.dimen.mav_stroke_default));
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
