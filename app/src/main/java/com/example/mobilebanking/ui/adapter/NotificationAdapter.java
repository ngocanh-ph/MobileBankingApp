package com.example.mobilebanking.ui.adapter;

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
import com.example.mobilebanking.databinding.ItemNotificationBinding;
import com.example.mobilebanking.domain.model.Notification;

import java.time.Instant;

/** Danh sách thông báo: icon theo loại, chấm tím cho thông báo chưa đọc, bấm để đánh dấu đã đọc. */
public class NotificationAdapter extends ListAdapter<Notification, NotificationAdapter.ViewHolder> {

    public interface OnNotificationClickListener {
        void onNotificationClick(@NonNull Notification notification);
    }

    private static final DiffUtil.ItemCallback<Notification> DIFF = new DiffUtil.ItemCallback<Notification>() {
        @Override
        public boolean areItemsTheSame(@NonNull Notification oldItem, @NonNull Notification newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Notification oldItem, @NonNull Notification newItem) {
            return oldItem.isRead() == newItem.isRead() && oldItem.getTitle().equals(newItem.getTitle());
        }
    };

    private final OnNotificationClickListener listener;

    public NotificationAdapter(@NonNull OnNotificationClickListener listener) {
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
            binding.tvTitle.setText(notification.getTitle());
            binding.tvBody.setText(notification.getBody());
            binding.tvTime.setText(timeLabel(context, notification.getCreatedAt()));
            binding.viewUnread.setVisibility(notification.isRead() ? View.GONE : View.VISIBLE);

            int icon;
            int circleBg;
            int tint;
            switch (notification.getType()) {
                case TRANSFER_RECEIVED:
                case DEPOSIT_RECEIVED:
                    icon = R.drawable.ic_receive;
                    circleBg = R.drawable.bg_circle_success;
                    tint = R.color.mav_state_success;
                    break;
                case TRANSFER_SENT:
                case PAYMENT_SENT:
                    icon = R.drawable.ic_send;
                    circleBg = R.drawable.bg_circle_danger;
                    tint = R.color.mav_state_danger;
                    break;
                case SECURITY_ALERT:
                case ACCOUNT_LOCKED:
                    icon = R.drawable.ic_shield;
                    circleBg = R.drawable.bg_circle_warning;
                    tint = R.color.mav_state_warning;
                    break;
                case LOAN_DUE_SOON:
                case LOAN_OVERDUE:
                    icon = R.drawable.ic_calendar;
                    circleBg = R.drawable.bg_circle_brand_tint;
                    tint = R.color.mav_icon_brand;
                    break;
                default:
                    icon = R.drawable.ic_percent;
                    circleBg = R.drawable.bg_circle_brand_tint;
                    tint = R.color.mav_icon_brand;
                    break;
            }
            binding.ivIcon.setImageResource(icon);
            binding.flIcon.setBackgroundResource(circleBg);
            ImageViewCompat.setImageTintList(binding.ivIcon, ContextCompat.getColorStateList(context, tint));
            binding.getRoot().setOnClickListener(v -> listener.onNotificationClick(notification));
        }

        /** "09:05 hôm nay", "Hôm qua" hoặc "08/10/2026". */
        private static String timeLabel(Context context, Instant createdAt) {
            switch (DateUtils.dayRelation(createdAt, Instant.now())) {
                case TODAY:
                    return context.getString(R.string.notification_time_today, DateUtils.formatTime(createdAt));
                case YESTERDAY:
                    return context.getString(R.string.notification_time_yesterday);
                default:
                    return DateUtils.formatDate(createdAt);
            }
        }
    }
}
