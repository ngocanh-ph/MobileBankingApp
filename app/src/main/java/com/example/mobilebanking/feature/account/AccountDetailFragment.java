package com.example.mobilebanking.feature.account;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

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
import com.example.mobilebanking.databinding.FragmentAccountDetailBinding;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.feature.withdraw.WithdrawFragment;
import com.example.mobilebanking.ui.adapter.TransactionAdapter;

/**
 * Chi tiết tài khoản: thẻ, lối tắt, thu/chi trong tháng (tài khoản thanh toán) và giao dịch gần đây.
 * Nhận số tài khoản qua argument "accountNumber".
 */
public class AccountDetailFragment extends Fragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";

    private FragmentAccountDetailBinding binding;
    private AccountDetailViewModel viewModel;
    private final TransactionAdapter adapter = new TransactionAdapter();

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
        binding.rvTransactions.setAdapter(adapter);

        binding.actionTransfer.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.transfer_graph));
        binding.actionReceive.setOnClickListener(v -> {
            Resource<com.example.mobilebanking.domain.model.Account> current = viewModel.getAccount().getValue();
            com.example.mobilebanking.domain.model.User user = ServiceLocator.authRepository().getCurrentUser();
            if (current != null && current.data != null && user != null) {
                ReceiveDialog.show(requireContext(), current.data, user.getDisplayName().toUpperCase(
                        java.util.Locale.ROOT));
            }
        });
        binding.actionStatement.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.statement_graph));
        binding.actionWithdraw.setOnClickListener(v -> {
            Resource<com.example.mobilebanking.domain.model.Account> current = viewModel.getAccount().getValue();
            if (current == null || current.data == null) {
                return;
            }
            if (current.data.getType() != AccountType.CHECKING) {
                Toast.makeText(requireContext(), R.string.account_detail_withdraw_checking_only,
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Bundle withdrawArgs = new Bundle();
            withdrawArgs.putString(WithdrawFragment.ARG_ACCOUNT_NUMBER, accountNumber);
            NavHostFragment.findNavController(this).navigate(R.id.withdraw_graph, withdrawArgs);
        });
        binding.sectionHistory.setOnActionClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.historyFragment));

        viewModel.getAccount().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR) {
                Toast.makeText(requireContext(), R.string.account_detail_not_found, Toast.LENGTH_SHORT).show();
                NavHostFragment.findNavController(this).popBackStack();
            } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                AccountCardBinder.bind(binding.accountCard, resource.data);
                binding.accountCard.setVisibility(View.VISIBLE);
                boolean checking = resource.data.getType() == AccountType.CHECKING;
                binding.statRow.setVisibility(checking ? View.VISIBLE : View.GONE);
            }
        });
        viewModel.getSummary().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                binding.statIncome.setAmount(Money.format(resource.data.getIncome()));
                binding.statExpense.setAmount(Money.format(resource.data.getExpense()));
            }
        });
        viewModel.getTransactions().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                adapter.submitList(resource.data);
                boolean empty = resource.data == null || resource.data.isEmpty();
                binding.rvTransactions.setVisibility(empty ? View.GONE : View.VISIBLE);
                binding.tvNoTransactions.setVisibility(empty ? View.VISIBLE : View.GONE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
