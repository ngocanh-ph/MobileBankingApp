package com.example.mobilebanking.presentation.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentOfficerHomeBinding;
import com.example.mobilebanking.databinding.ItemOfficerRowBinding;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.navigation.NavController;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.presentation.common.dialog.LogoutConfirmDialog;

import java.util.Locale;

/**
 * Tổng quan của cán bộ (Figma: Officer · Tổng quan): số liệu hôm nay, bốn lối tắt nghiệp vụ và khách hàng gần đây.
 * Cán bộ đăng nhập vào đây, không vào Home của khách hàng.
 */
public class OfficerHomeFragment extends OfficerFragment {

    private FragmentOfficerHomeBinding binding;
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOfficerHomeBinding.inflate(inflater, container, false);
        // Hero tràn qua status bar nên chỉ phần thân nhận inset dưới
        SystemBars.applyInsetsPadding(binding.officerBody, false, true);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OfficerViewModel viewModel = officerViewModel();
        User officer = ServiceLocator.authRepository().getCurrentUser();
        binding.tvOfficerName.setText(officer == null ? "" : officer.getDisplayName().toUpperCase(Locale.ROOT));
        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            ServiceLocator.authRepository().logout();
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
        }));
        NavController nav = NavHostFragment.findNavController(this);
        addRow(R.drawable.ic_users, R.string.officer_row_create_title, R.string.officer_row_create_sub, () -> {
            viewModel.resetCustomerFlow();
            nav.navigate(R.id.action_officer_home_to_create_customer);
        });
        addRow(R.drawable.ic_search, R.string.officer_row_lookup_title, R.string.officer_row_lookup_sub,
                () -> nav.navigate(R.id.action_officer_home_to_lookup));
        addRow(R.drawable.ic_wallet, R.string.officer_row_account_title, R.string.officer_row_account_sub, () -> {
            viewModel.selectCustomer(null);
            nav.navigate(R.id.action_officer_home_to_open_account);
        });
        addRow(R.drawable.ic_building, R.string.officer_row_loan_title, R.string.officer_row_loan_sub, () -> {
            viewModel.selectCustomer(null);
            nav.navigate(R.id.action_officer_home_to_mortgage);
        });
        addRow(R.drawable.ic_percent, R.string.officer_row_rates_title, R.string.officer_row_rates_sub,
                () -> nav.navigate(R.id.action_officer_home_to_rates));
    }

    private void addRow(@DrawableRes int icon, @StringRes int title, @StringRes int sub, @NonNull Runnable onClick) {
        ItemOfficerRowBinding row = ItemOfficerRowBinding.inflate(getLayoutInflater(), binding.listActions, false);
        row.ivIcon.setImageResource(icon);
        row.tvTitle.setText(title);
        row.tvSub.setText(sub);
        row.getRoot().setOnClickListener(v -> onClick.run());
        binding.listActions.addView(row.getRoot());
    }

    @Override
    public void onStart() {
        super.onStart();
        // Header tím đậm: icon status bar màu sáng
        SystemBars.setLightStatusBar(requireActivity(), false);
    }

    @Override
    public void onStop() {
        super.onStop();
        SystemBars.setLightStatusBar(requireActivity(), true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
