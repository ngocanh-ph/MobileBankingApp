package com.example.mobilebanking.presentation.feature.account;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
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
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentAccountListBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.presentation.common.adapter.AccountListAdapter;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.history.HistoryFragment;
import java.util.List;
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
        adapter = new AccountListAdapter(account -> AccountNavigator.open(this, account), new AccountListAdapter.CheckingActions() {
            @Override
            public void onCopy(@NonNull Account account) {
                copyNumber(account);
            }

            @Override
            public void onHistory(@NonNull Account account) {
                Bundle args = new Bundle();
                args.putString(HistoryFragment.ARG_ACCOUNT, account.getNumber());
                NavHostFragment.findNavController(AccountListFragment.this).navigate(R.id.historyFragment, args);
            }

            @Override
            public void onDetail(@NonNull Account account) {
                AccountNavigator.open(AccountListFragment.this, account);
            }
        });
        binding.rvAccounts.setAdapter(adapter);
        // Đổi nhóm là thay cả danh sách (thẻ khác loại, khác chiều cao): tắt animation xóa/thêm/di chuyển để khỏi giật
        binding.rvAccounts.setItemAnimator(null);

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
                MavToast.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            }
        });
        binding.btnOpenSaving.setOnClickListener(
                v -> NavHostFragment.findNavController(this).navigate(android.net.Uri.parse("mavbank://saving/open")));
        viewModel.getVisibleAccounts().observe(getViewLifecycleOwner(), accounts -> {
            adapter.submitList(accounts);
            // Khách tự mở sổ tiết kiệm mới ở nhóm Tiết kiệm
            binding.btnOpenSaving.setVisibility(viewModel.getFilter() == AccountListViewModel.Filter.SAVING
                    ? View.VISIBLE : View.GONE);
            renderTotal(accounts);
            binding.tvEmpty.setText(emptyText(viewModel.getFilter()));
            binding.tvEmpty.setVisibility(accounts.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    /** Tổng số dư chỉ hiện ở nhóm Thanh toán: cộng các tài khoản thanh toán chưa đóng. */
    private void renderTotal(@NonNull List<Account> accounts) {
        boolean checking = viewModel.getFilter() == AccountListViewModel.Filter.CHECKING;
        binding.groupTotal.setVisibility(checking ? View.VISIBLE : View.GONE);
        long sum = 0;
        for (Account account : accounts) {
            if (account.getType() == AccountType.CHECKING && account.getStatus() != AccountStatus.CLOSED) {
                sum += account.getBalance();
            }
        }
        binding.tvTotal.setText(Money.format(sum));
    }

    private void copyNumber(@NonNull Account account) {
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.accounts_cd_copy), account.getNumber()));
        }
        MavToast.show(requireContext(), R.string.accounts_copied);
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
