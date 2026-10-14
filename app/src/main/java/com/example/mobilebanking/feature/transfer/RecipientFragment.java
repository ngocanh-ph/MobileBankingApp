package com.example.mobilebanking.feature.transfer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentRecipientBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.ui.adapter.RecentRecipientAdapter;
import com.example.mobilebanking.ui.adapter.RecipientAdapter;
import com.google.android.material.snackbar.Snackbar;

/** Chọn người nhận: chip Danh bạ / Tài khoản mới / Gần đây, ô tìm kiếm, dải người nhận gần đây và danh bạ. */
public class RecipientFragment extends TransferFragment {

    private FragmentRecipientBinding binding;
    private TransferViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRecipientBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = transferViewModel();

        RecipientAdapter contactsAdapter = new RecipientAdapter(this::onRecipientChosen);
        RecentRecipientAdapter recentAdapter = new RecentRecipientAdapter(this::onRecipientChosen);
        binding.rvContacts.setAdapter(contactsAdapter);
        binding.rvRecent.setAdapter(recentAdapter);

        binding.chipGroup.check(chipFor(viewModel.getTab().getValue()));
        binding.chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chipNewAccount) {
                // "Tài khoản mới" là một màn riêng: mở nó và giữ chip hiện tại cho lúc quay lại
                group.check(chipFor(viewModel.getTab().getValue()));
                openNewAccount();
            } else {
                viewModel.setTab(id == R.id.chipRecent
                        ? TransferViewModel.RecipientTab.RECENT : TransferViewModel.RecipientTab.CONTACTS);
            }
        });
        binding.searchField.setOnQueryChangedListener(viewModel::setQuery);
        binding.headerContacts.setOnActionClickListener(v -> openNewAccount());
        binding.headerRecent.setOnActionClickListener(v -> {
            viewModel.setTab(TransferViewModel.RecipientTab.RECENT);
            binding.chipGroup.check(R.id.chipRecent);
        });

        viewModel.getTab().observe(getViewLifecycleOwner(), tab -> {
            boolean recent = tab == TransferViewModel.RecipientTab.RECENT;
            binding.recentSection.setVisibility(recent ? View.GONE : View.VISIBLE);
            binding.headerContacts.setTitle(getString(recent
                    ? R.string.recipient_recent_title : R.string.recipient_contacts_title));
            binding.headerContacts.setActionText(recent ? null : getString(R.string.recipient_add_new));
        });
        viewModel.getContacts().observe(getViewLifecycleOwner(), recipients -> {
            contactsAdapter.submitList(recipients);
            binding.tvEmpty.setVisibility(recipients.isEmpty() ? View.VISIBLE : View.GONE);
        });
        viewModel.getRecentRecipients().observe(getViewLifecycleOwner(), recentAdapter::submitList);
        viewModel.getLoadErrors().observe(getViewLifecycleOwner(), this::showLoadError);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void showLoadError(@NonNull Event<String> event) {
        String message = event.getContentIfNotHandled();
        if (message != null) {
            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        }
    }

    private static int chipFor(@Nullable TransferViewModel.RecipientTab tab) {
        return tab == TransferViewModel.RecipientTab.RECENT ? R.id.chipRecent : R.id.chipContacts;
    }

    private void openNewAccount() {
        viewModel.resetNewAccountForm();
        NavHostFragment.findNavController(this).navigate(R.id.action_recipient_to_new_account);
    }

    private void onRecipientChosen(@NonNull Recipient recipient) {
        Account source = viewModel.getSourceAccount().getValue();
        if (recipient.isInternal() && source != null && recipient.getAccountNumber().equals(source.getNumber())) {
            Snackbar.make(binding.getRoot(), R.string.recipient_same_account, Snackbar.LENGTH_LONG).show();
            return;
        }
        viewModel.selectRecipient(recipient);
        NavHostFragment.findNavController(this).navigate(R.id.action_recipient_to_amount);
    }
}
