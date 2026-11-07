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
import com.example.mobilebanking.ui.util.MavToast;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentAccountDetailBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.Branch;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.ui.adapter.AccountAdapter;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Chi tiết tài khoản: thẻ tóm tắt (số tài khoản, số dư, nút Lịch sử giao dịch), nút Nạp tiền (tài khoản thanh toán),
 * khối thông tin tài khoản và khối chi nhánh mở. Nhận số tài khoản qua argument "accountNumber".
 */
public class AccountDetailFragment extends Fragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private FragmentAccountDetailBinding binding;
    private AccountDetailViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAccountDetailBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        String accountNumber = getArguments() == null ? null : getArguments().getString(ARG_ACCOUNT_NUMBER);
        if (accountNumber == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(AccountDetailViewModel.class);
        viewModel.load(accountNumber);

        binding.btnDeposit.setOnClickListener(v -> {
            android.os.Bundle receiveArgs = new android.os.Bundle();
            receiveArgs.putString("accountNumber", accountNumber);
            NavHostFragment.findNavController(this).navigate(R.id.receiveMoneyFragment, receiveArgs);
        });
        binding.btnHistory.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.historyFragment));

        viewModel.getAccount().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR) {
                MavToast.show(requireContext(), R.string.account_detail_not_found);
                NavHostFragment.findNavController(this).popBackStack();
            } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                bindAccount(resource.data);
            }
        });
        viewModel.getOpenedBranch().observe(getViewLifecycleOwner(), this::bindBranch);
    }

    private void bindBranch(@Nullable Branch branch) {
        binding.cardBranch.setVisibility(branch == null ? View.GONE : View.VISIBLE);
        if (branch != null) {
            binding.tvBranchName.setText(branch.getName());
            binding.tvBranchPhone.setText(branch.getPhone());
            binding.tvBranchAddress.setText(branch.getAddress());
        }
    }

    private void bindAccount(@NonNull Account account) {
        String balance = Money.format(account.getBalance());
        binding.tvSummaryNumber.setText(account.getFormattedNumber());
        binding.tvSummaryBalance.setText(balance);
        binding.tvBalance.setText(balance);
        binding.tvOpened.setText(account.getOpenedAt() == null ? "—"
                : DATE_FORMAT.format(account.getOpenedAt().atZone(VIETNAM_ZONE)));

        // Chỉ tài khoản thanh toán có nạp tiền và số dư khả dụng
        boolean checking = account.getType() == AccountType.CHECKING;
        binding.rowActions.setVisibility(checking ? View.VISIBLE : View.GONE);
        binding.rowAvailable.setVisibility(checking ? View.VISIBLE : View.GONE);
        binding.dividerAvailable.setVisibility(checking ? View.VISIBLE : View.GONE);
        if (checking) {
            binding.tvAvailable.setText(balance);
        }

        // Lãi suất chỉ có ở sổ tiết kiệm và khoản vay có lãi
        Double rate = account.getAnnualRatePercent();
        boolean hasRate = rate != null;
        binding.rowRate.setVisibility(hasRate ? View.VISIBLE : View.GONE);
        binding.dividerRate.setVisibility(hasRate ? View.VISIBLE : View.GONE);
        if (hasRate) {
            binding.tvRate.setText(getString(R.string.account_detail_rate_value, AccountAdapter.formatRate(rate)));
        }

        User user = ServiceLocator.authRepository().getCurrentUser();
        binding.tvOwner.setText(user == null ? "" : user.getDisplayName().toUpperCase(Locale.ROOT));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
