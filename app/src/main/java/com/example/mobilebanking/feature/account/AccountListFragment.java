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
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentAccountListBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.mobilebanking.ui.adapter.AccountAdapter;
import com.google.android.material.snackbar.Snackbar;

/** Danh sách tài khoản: tổng tài sản, chip lọc theo loại và các tài khoản. Bấm một dòng để xem chi tiết. */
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

        adapter = new AccountAdapter(account -> {
            Bundle args = new Bundle();
            args.putString("accountNumber", account.getNumber());
            // Tiết kiệm và khoản vay có màn chi tiết riêng; tài khoản thanh toán dùng màn chi tiết tài khoản
            switch (account.getType()) {
                case SAVING:
                    NavHostFragment.findNavController(this).navigate(R.id.saving_graph, args);
                    break;
                case MORTGAGE:
                    NavHostFragment.findNavController(this).navigate(R.id.loan_graph, args);
                    break;
                default:
                    NavHostFragment.findNavController(this).navigate(R.id.action_account_list_to_detail, args);
                    break;
            }
        });
        binding.rvAccounts.setAdapter(adapter);
        // Khách không tự mở tài khoản (đề bài): tài khoản do cán bộ mở tại quầy
        binding.btnAddAccount.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.counter_title)
                .setMessage(R.string.counter_body)
                .setNegativeButton(R.string.counter_close, null)
                .setPositiveButton(R.string.counter_branches, (d, w) ->
                        NavHostFragment.findNavController(this).navigate(R.id.branchMapFragment))
                .show());

        binding.chipGroup.check(chipFor(viewModel.getFilter()));
        binding.chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                viewModel.setFilter(filterFor(checkedIds.get(0)));
            }
        });

        viewModel.getAccounts().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR && resource.message != null) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getTotalAssets().observe(getViewLifecycleOwner(), total ->
                binding.tvTotalAssets.setText(Money.format(total == null ? 0 : total)));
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

    private static int chipFor(AccountListViewModel.Filter filter) {
        switch (filter) {
            case CHECKING:
                return R.id.chipChecking;
            case SAVING:
                return R.id.chipSaving;
            case MORTGAGE:
                return R.id.chipLoan;
            default:
                return R.id.chipAll;
        }
    }

    private static AccountListViewModel.Filter filterFor(int chipId) {
        if (chipId == R.id.chipChecking) {
            return AccountListViewModel.Filter.CHECKING;
        } else if (chipId == R.id.chipSaving) {
            return AccountListViewModel.Filter.SAVING;
        } else if (chipId == R.id.chipLoan) {
            return AccountListViewModel.Filter.MORTGAGE;
        }
        return AccountListViewModel.Filter.ALL;
    }
}
