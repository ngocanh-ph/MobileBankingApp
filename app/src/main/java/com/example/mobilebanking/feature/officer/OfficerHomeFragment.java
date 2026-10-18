package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentOfficerHomeBinding;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.ui.adapter.OfficerCustomerAdapter;
import com.example.mobilebanking.ui.dialog.LogoutConfirmDialog;

/**
 * Tổng quan của cán bộ (Figma: Officer · Tổng quan): số liệu hôm nay, bốn lối tắt nghiệp vụ và khách hàng gần đây.
 * Cán bộ đăng nhập vào đây, không vào Home của khách hàng.
 */
public class OfficerHomeFragment extends OfficerFragment {

    private FragmentOfficerHomeBinding binding;
    private final OfficerCustomerAdapter adapter = new OfficerCustomerAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOfficerHomeBinding.inflate(inflater, container, false);
        // Header tím tràn qua status bar nên chỉ header nhận inset trên; phần thân nhận inset dưới
        SystemBars.applyInsetsPadding(binding.header, true, false);
        SystemBars.applyInsetsPadding(binding.officerBody, false, true);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OfficerViewModel viewModel = officerViewModel();
        User officer = ServiceLocator.authRepository().getCurrentUser();
        binding.tvOfficerName.setText(officer == null ? "" : officer.getDisplayName());
        binding.tvAvatar.setText(officer == null ? "" : officer.getInitial());
        binding.rvCustomers.setAdapter(adapter);

        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            ServiceLocator.authRepository().logout();
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
        }));
        binding.actionCreateCustomer.setOnClickListener(v -> {
            viewModel.resetCustomerFlow();
            NavHostFragment.findNavController(this).navigate(R.id.action_officer_home_to_create_customer);
        });
        binding.actionOpenAccount.setOnClickListener(v -> {
            viewModel.selectCustomer(null);
            NavHostFragment.findNavController(this).navigate(R.id.action_officer_home_to_open_account);
        });
        binding.actionCreateLoan.setOnClickListener(v -> {
            viewModel.selectCustomer(null);
            NavHostFragment.findNavController(this).navigate(R.id.action_officer_home_to_mortgage);
        });
        binding.actionLookup.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_officer_home_to_lookup));
        binding.actionRates.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_officer_home_to_rates));
        binding.sectionRecent.setOnActionClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_officer_home_to_lookup));

        viewModel.getStats().observe(getViewLifecycleOwner(), stats -> {
            binding.statNewCustomers.setAmount(Integer.toString(stats.newCustomers));
            binding.statAccountsOpened.setAmount(Integer.toString(stats.accountsOpened));
        });
        viewModel.getRecentCustomers().observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            boolean empty = list == null || list.isEmpty();
            binding.rvCustomers.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.tvNoCustomers.setVisibility(empty ? View.VISIBLE : View.GONE);
        });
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
