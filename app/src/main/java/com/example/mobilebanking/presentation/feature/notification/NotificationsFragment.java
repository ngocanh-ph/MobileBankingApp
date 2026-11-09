package com.example.mobilebanking.presentation.feature.notification;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentNotificationsBinding;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/**
 * Thông báo của khách (mở từ chuông ở Trang chủ): trừ tiền, nhận tiền, nhắc nợ, đổi lãi suất... Bấm một thông báo thì
 * đánh dấu đã đọc và mở màn liên quan nếu có (ví dụ chi tiết tài khoản). Màn này tự thiết kế theo design system vì Figma
 * V3 mới có chuông.
 */
public class NotificationsFragment extends Fragment {

    private FragmentNotificationsBinding binding;
    private NotificationsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(NotificationsViewModel.class);
        NotificationAdapter adapter = new NotificationAdapter(this::open);
        binding.rvNotifications.setAdapter(adapter);
        viewModel.getNotifications().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR) {
                MavToast.make(binding.getRoot(), R.string.notif_error, Snackbar.LENGTH_LONG).show();
            } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                adapter.submitList(resource.data);
                binding.tvNotificationsEmpty.setVisibility(resource.data.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }

    private void open(@NonNull Notification notification) {
        viewModel.markAsRead(notification);
        String link = notification.getDeepLink();
        if (link == null || link.isEmpty()) {
            return;
        }
        try {
            NavHostFragment.findNavController(this).navigate(Uri.parse("mavbank://" + link));
        } catch (IllegalArgumentException e) {
            // Đích không có trong đồ thị điều hướng: chỉ đánh dấu đã đọc
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
