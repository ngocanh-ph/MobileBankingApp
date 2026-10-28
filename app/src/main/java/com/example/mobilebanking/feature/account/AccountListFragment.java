package com.example.mobilebanking.feature.account;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentAccountListBinding;
import com.example.mobilebanking.ui.adapter.AccountAdapter;
import com.google.android.material.snackbar.Snackbar;

/** Danh sách 3 loại tài khoản của khách (Figma V3). Bấm một thẻ để xem chi tiết đúng loại. */
public class AccountListFragment extends Fragment {

    private FragmentAccountListBinding binding;
    private AccountListViewModel viewModel;
    private AccountAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAccountListBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(AccountListViewModel.class);

        adapter = new AccountAdapter(account -> AccountNavigator.open(this, account));
        binding.rvAccounts.setAdapter(adapter);

        viewModel.getAccounts().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR && resource.message != null) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getVisibleAccounts().observe(getViewLifecycleOwner(), accounts -> {
            adapter.submitList(accounts);
            binding.tvEmpty.setVisibility(accounts.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
