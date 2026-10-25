package com.example.mobilebanking.feature.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentDevicesBinding;
import com.example.mobilebanking.domain.model.Device;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/** Thiết bị đã đăng nhập (Figma): thiết bị này và các thiết bị khác; đăng xuất một thiết bị khác sau khi xác nhận. */
public class DevicesFragment extends Fragment {

    private FragmentDevicesBinding binding;
    private DevicesViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDevicesBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(DevicesViewModel.class);
        DeviceAdapter adapter = new DeviceAdapter(this::confirmLogout);
        binding.rvDevices.setAdapter(adapter);
        viewModel.getDevices().observe(getViewLifecycleOwner(), adapter::submitList);
    }

    private void confirmLogout(@NonNull Device device) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dev_confirm_title)
                .setMessage(getString(R.string.dev_confirm_body, device.getName()))
                .setNegativeButton(R.string.pin_cancel, null)
                .setPositiveButton(R.string.dev_logout, (d, w) -> {
                    viewModel.remove(device.getId(), result -> {
                        if (binding == null) {
                            return;
                        }
                        String message = result == null ? getString(R.string.dev_remove_failed)
                                : result == DeviceRepository.RemoveResult.CURRENT_DEVICE
                                ? getString(R.string.dev_cant_remove)
                                : getString(R.string.dev_removed, device.getName());
                        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                    });
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
