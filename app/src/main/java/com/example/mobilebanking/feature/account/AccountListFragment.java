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
import com.example.mobilebanking.ui.adapter.AccountListAdapter;
import com.google.android.material.snackbar.Snackbar;

/**
 * Danh sách tài khoản (Figma V3): ba nhóm Thanh toán, Tiết kiệm, Tiền vay chọn bằng chip, mỗi nhóm một kiểu thẻ.
 * Mặc định mở nhóm Thanh toán. Bấm một thẻ để xem chi tiết đúng loại.
 */
public class AccountListFragment extends Fragment {

    private FragmentAccountListBinding binding;
    private AccountListViewModel viewModel;
    private AccountListAdapter adapter;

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

        // Tab Tài khoản nằm trên Trang chủ trong back stack: mũi tên quay về Trang chủ
        binding.header.setOnBackClickListener(v -> {
            if (!NavHostFragment.findNavController(this).popBackStack()) {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });
        adapter = new AccountListAdapter(account -> AccountNavigator.open(this, account));
        binding.rvAccounts.setAdapter(adapter);

        selectChip(viewModel.getFilter());
        binding.chipsAccountType.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            viewModel.setFilter(id == R.id.chipSaving ? AccountListViewModel.Filter.SAVING
                    : id == R.id.chipLoan ? AccountListViewModel.Filter.MORTGAGE
                    : AccountListViewModel.Filter.CHECKING);
        });

        viewModel.getAccounts().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR && resource.message != null) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getVisibleAccounts().observe(getViewLifecycleOwner(), accounts -> {
            adapter.submitList(accounts);
            binding.tvEmpty.setText(emptyText(viewModel.getFilter()));
            binding.tvEmpty.setVisibility(accounts.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void selectChip(@NonNull AccountListViewModel.Filter filter) {
        switch (filter) {
            case SAVING:
                binding.chipsAccountType.check(R.id.chipSaving);
                break;
            case MORTGAGE:
                binding.chipsAccountType.check(R.id.chipLoan);
                break;
            default:
                binding.chipsAccountType.check(R.id.chipChecking);
                break;
        }
    }

    private int emptyText(@NonNull AccountListViewModel.Filter filter) {
        switch (filter) {
            case SAVING:
                return R.string.accounts_empty_saving;
            case MORTGAGE:
                return R.string.accounts_empty_loan;
            default:
                return R.string.accounts_empty_checking;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
