package com.example.mobilebanking.feature.settings;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.databinding.ItemDeviceBinding;
import com.example.mobilebanking.domain.model.Device;

import java.util.function.Consumer;

/** Thiết bị đã đăng nhập (Figma): thiết bị này nổi bật và không có nút đăng xuất; thiết bị khác có nút "Đăng xuất". */
class DeviceAdapter extends ListAdapter<Device, DeviceAdapter.Holder> {

    private final Consumer<Device> onLogout;

    DeviceAdapter(@NonNull Consumer<Device> onLogout) {
        super(new DiffUtil.ItemCallback<Device>() {
            @Override
            public boolean areItemsTheSame(@NonNull Device a, @NonNull Device b) {
                return a.getId().equals(b.getId());
            }

            @Override
            public boolean areContentsTheSame(@NonNull Device a, @NonNull Device b) {
                return a.getName().equals(b.getName()) && a.isCurrent() == b.isCurrent();
            }
        });
        this.onLogout = onLogout;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemDeviceBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Device device = getItem(position);
        Context context = holder.binding.getRoot().getContext();
        holder.binding.tvName.setText(device.getName());
        if (device.isCurrent()) {
            holder.binding.tvLine.setText(device.getLocation().isEmpty()
                    ? context.getString(R.string.dev_this_line_no_place)
                    : context.getString(R.string.dev_this_line, device.getLocation()));
            holder.binding.tvLine.setTextColor(ContextCompat.getColor(context, R.color.mav_state_success));
            holder.binding.flIcon.setBackgroundResource(R.drawable.bg_icon_tile_brand);
            ImageViewCompat.setImageTintList(holder.binding.ivIcon,
                    ContextCompat.getColorStateList(context, R.color.mav_icon_brand));
            holder.binding.btnLogout.setVisibility(View.GONE);
        } else {
            String when = DateUtils.formatDate(device.getLastActiveAt()) + " " + DateUtils.formatTime(device.getLastActiveAt());
            // Thiết bị thật không thu thập vị trí: chỉ hiện thời gian hoạt động gần nhất
            holder.binding.tvLine.setText(device.getLocation().isEmpty() ? when
                    : context.getString(R.string.dev_line, device.getLocation(), when));
            holder.binding.tvLine.setTextColor(ContextCompat.getColor(context, R.color.mav_text_secondary));
            holder.binding.flIcon.setBackgroundResource(R.drawable.bg_icon_tile);
            ImageViewCompat.setImageTintList(holder.binding.ivIcon,
                    ContextCompat.getColorStateList(context, R.color.mav_icon_muted));
            holder.binding.btnLogout.setVisibility(View.VISIBLE);
            holder.binding.btnLogout.setContentDescription(context.getString(R.string.dev_cd_logout, device.getName()));
            holder.binding.btnLogout.setOnClickListener(v -> onLogout.accept(device));
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemDeviceBinding binding;

        Holder(@NonNull ItemDeviceBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
