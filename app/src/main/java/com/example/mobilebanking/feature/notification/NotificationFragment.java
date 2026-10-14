package com.example.mobilebanking.feature.notification;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentNotificationBinding;
import com.example.mobilebanking.ui.adapter.NotificationAdapter;
import com.google.android.material.snackbar.Snackbar;

/** Thông báo: chip lọc Tất cả/Giao dịch/Bảo mật; bấm một thông báo chưa đọc thì đánh dấu đã đọc. */
public class NotificationFragment extends Fragment {

    private FragmentNotificationBinding binding;
    private NotificationViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(NotificationViewModel.class);

        NotificationAdapter adapter = new NotificationAdapter(viewModel::markAsRead);
        binding.rvNotifications.setAdapter(adapter);

        binding.chipGroup.check(chipFor(viewModel.getFilter()));
        binding.chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                viewModel.setFilter(filterFor(checkedIds.get(0)));
            }
        });

        viewModel.getVisibleNotifications().observe(getViewLifecycleOwner(), notifications -> {
            adapter.submitList(notifications);
            binding.tvEmpty.setVisibility(notifications.isEmpty() ? View.VISIBLE : View.GONE);
        });
        viewModel.getMarkReadEvents().observe(getViewLifecycleOwner(), event -> {
            Resource<Boolean> resource = event.getContentIfNotHandled();
            if (resource != null && resource.status == Resource.Status.ERROR && resource.message != null) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static int chipFor(NotificationViewModel.Filter filter) {
        switch (filter) {
            case TRANSACTIONS:
                return R.id.chipTransactions;
            case SECURITY:
                return R.id.chipSecurity;
            default:
                return R.id.chipAll;
        }
    }

    private static NotificationViewModel.Filter filterFor(int chipId) {
        if (chipId == R.id.chipTransactions) {
            return NotificationViewModel.Filter.TRANSACTIONS;
        } else if (chipId == R.id.chipSecurity) {
            return NotificationViewModel.Filter.SECURITY;
        }
        return NotificationViewModel.Filter.ALL;
    }
}
