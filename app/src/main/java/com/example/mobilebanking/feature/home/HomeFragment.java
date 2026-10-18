package com.example.mobilebanking.feature.home;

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
import com.example.mobilebanking.databinding.FragmentHomeBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.feature.account.AccountCardBinder;
import com.example.mobilebanking.feature.placeholder.PlaceholderFragment;
import com.example.mobilebanking.ui.adapter.TransactionAdapter;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/** Trang chủ: lời chào, Account Card (ẩn/hiện số dư), lối tắt, giao dịch gần đây, chuông thông báo. */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private final TransactionAdapter adapter = new TransactionAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        // Header tím tràn qua status bar nên chỉ header nhận inset trên; nội dung nhận inset dưới
        SystemBars.applyInsetsPadding(binding.header, true, false);
        SystemBars.applyInsetsPadding(binding.homeContent, false, true);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(HomeViewModel.class);
        User user = viewModel.getUser();
        if (user == null) {
            // Phiên đã mất (tiến trình bị hệ thống hủy): về Login
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
            return;
        }
        binding.tvName.setText(user.getGivenName());
        binding.tvAvatar.setText(user.getInitial());
        binding.rvTransactions.setAdapter(adapter);

        binding.btnNotifications.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_home_to_notifications));
        binding.accountCard.setOnClickListener(v -> openAccountDetail(viewModel.getPrimaryAccount().getValue()));
        binding.actionTransfer.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.transfer_graph));
        binding.actionUtilities.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.utilities_graph));
        binding.actionBranches.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.branchMapFragment));
        binding.actionAssistant.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.chatFragment));
        binding.sectionRecent.setOnActionClickListener(v ->
                PlaceholderFragment.open(this, R.string.placeholder_title_transactions));

        viewModel.getAccounts().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR && resource.message != null) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            } else if (resource.status == Resource.Status.SUCCESS) {
                boolean empty = resource.data == null || resource.data.isEmpty();
                binding.tvNoAccount.setVisibility(empty ? View.VISIBLE : View.GONE);
                binding.accountCard.setVisibility(empty ? View.GONE : binding.accountCard.getVisibility());
            }
        });
        viewModel.getPrimaryAccount().observe(getViewLifecycleOwner(), account -> {
            if (account != null) {
                AccountCardBinder.bind(binding.accountCard, account);
                binding.accountCard.setVisibility(View.VISIBLE);
            }
        });
        viewModel.getRecentTransactions().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                List<com.example.mobilebanking.domain.model.Transaction> data = resource.data;
                adapter.submitList(data);
                boolean empty = data == null || data.isEmpty();
                binding.rvTransactions.setVisibility(empty ? View.GONE : View.VISIBLE);
                binding.tvNoTransactions.setVisibility(empty ? View.VISIBLE : View.GONE);
            }
        });
        viewModel.getUnreadCount().observe(getViewLifecycleOwner(), count -> {
            boolean unread = count != null && count > 0;
            binding.viewUnreadDot.setVisibility(unread ? View.VISIBLE : View.GONE);
            binding.btnNotifications.setContentDescription(getString(
                    unread ? R.string.home_cd_unread_notifications : R.string.home_cd_notifications));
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

    private void openAccountDetail(@Nullable Account account) {
        if (account == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString("accountNumber", account.getNumber());
        NavHostFragment.findNavController(this).navigate(R.id.accountDetailFragment, args);
    }
}
