package com.example.mobilebanking.presentation.feature.notification;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.databinding.ItemNotificationBinding;
import com.example.mobilebanking.domain.model.system.Notification;

/** Danh sách thông báo: icon và màu theo loại (tiền ra, tiền vào, nhắc nợ/bảo mật, lãi suất), chấm khi chưa đọc. */
class NotificationAdapter extends ListAdapter<Notification, NotificationAdapter.ViewHolder> {

    interface OnNotificationClickListener {
        void onClick(@NonNull Notification notification);
    }

    private static final DiffUtil.ItemCallback<Notification> DIFF = new DiffUtil.ItemCallback<Notification>() {
        @Override
        public boolean areItemsTheSame(@NonNull Notification oldItem, @NonNull Notification newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Notification oldItem, @NonNull Notification newItem) {
            return oldItem.isRead() == newItem.isRead() && oldItem.getBody().equals(newItem.getBody());
        }
    };

    private final OnNotificationClickListener listener;

    NotificationAdapter(@NonNull OnNotificationClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemNotificationBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemNotificationBinding binding;

        ViewHolder(@NonNull ItemNotificationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Notification notification, @NonNull OnNotificationClickListener listener) {
            Context context = binding.getRoot().getContext();
            @DrawableRes int icon;
            @DrawableRes int tile;
            @ColorRes int tint;
            switch (notification.getType()) {
                case TRANSFER_SENT:
                case PAYMENT_SENT:
                    icon = R.drawable.ic_send;
                    tile = R.drawable.bg_icon_tile_danger;
                    tint = R.color.mav_state_danger;
                    break;
                case TRANSFER_RECEIVED:
                case DEPOSIT_RECEIVED:
                    icon = R.drawable.ic_receive;
                    tile = R.drawable.bg_icon_tile_success;
                    tint = R.color.mav_state_success;
                    break;
                case LOAN_DUE_SOON:
                case LOAN_OVERDUE:
                case ACCOUNT_LOCKED:
                case SECURITY_ALERT:
                    icon = R.drawable.ic_shield;
                    tile = R.drawable.bg_icon_tile_warning;
                    tint = R.color.mav_state_warning;
                    break;
                case KYC_ENROLLED:
                    icon = R.drawable.ic_scan_face;
                    tile = R.drawable.bg_icon_tile_brand;
                    tint = R.color.mav_icon_brand;
                    break;
                default:
                    icon = R.drawable.ic_trending_up;
                    tile = R.drawable.bg_icon_tile_brand;
                    tint = R.color.mav_icon_brand;
                    break;
            }
            binding.flNotifIcon.setBackgroundResource(tile);
            binding.ivNotifIcon.setImageResource(icon);
            ImageViewCompat.setImageTintList(binding.ivNotifIcon, context.getColorStateList(tint));
            binding.tvNotifTitle.setText(notification.getTitle());
            binding.tvNotifBody.setText(notification.getBody());
            binding.tvNotifTime.setText(DateUtils.formatDateTimeShort(notification.getCreatedAt()));
            binding.dotNotifUnread.setVisibility(notification.isRead() ? View.GONE : View.VISIBLE);
            binding.getRoot().setOnClickListener(v -> listener.onClick(notification));
        }
    }
}
