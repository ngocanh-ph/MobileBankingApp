package com.example.mobilebanking.presentation.feature.chatbot;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentChatBinding;
import com.example.mobilebanking.domain.service.chatbot.ChatLink;
import com.example.mobilebanking.domain.service.history.TransactionHistory;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.history.HistoryFragment;
import com.example.mobilebanking.presentation.feature.loan.LoanDetailFragment;
import com.example.mobilebanking.presentation.feature.saving.SavingDetailFragment;
import com.google.android.material.chip.Chip;

/**
 * Trợ lý MAV (Figma: Trợ lý AI): bong bóng trò chuyện, gợi ý nhanh, ô nhập. Câu trả lời có thể kèm nút dẫn tới màn
 * hình tương ứng. Màn này hiện số dư nên chặn chụp màn hình (FLAG_SECURE).
 */
public class ChatFragment extends Fragment {

    private static final int[] SUGGESTIONS = {
            R.string.chat_suggest_balance, R.string.chat_suggest_branch};

    private FragmentChatBinding binding;
    private ChatViewModel viewModel;
    private ChatAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentChatBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(ChatViewModel.class);
        adapter = new ChatAdapter(this::open);
        binding.rvMessages.setAdapter(adapter);

        binding.btnSend.setOnClickListener(v -> sendTyped());
        binding.etMessage.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendTyped();
                return true;
            }
            return false;
        });
        for (@StringRes int label : SUGGESTIONS) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipSuggestions, false);
            chip.setText(label);
            chip.setCheckable(false);
            chip.setOnClickListener(v -> viewModel.send(getString(label)));
            binding.chipSuggestions.addView(chip);
        }

        viewModel.getMessages().observe(getViewLifecycleOwner(), messages -> {
            adapter.submitList(messages, () -> {
                if (binding != null && !messages.isEmpty()) {
                    binding.rvMessages.smoothScrollToPosition(messages.size() - 1);
                }
            });
        });
    }

    private void sendTyped() {
        String text = binding.etMessage.getText() == null ? "" : binding.etMessage.getText().toString();
        if (text.trim().isEmpty()) {
            return;
        }
        binding.etMessage.setText("");
        viewModel.send(text);
    }

    /** Nút trong bong bóng: đi tới màn hình tương ứng của app. */
    private void open(@NonNull ChatLink link, @Nullable String arg) {
        NavController nav = NavHostFragment.findNavController(this);
        Bundle args = new Bundle();
        switch (link) {
            case HISTORY:
                nav.navigate(R.id.historyFragment);
                break;
            case HISTORY_THIS_MONTH:
                args.putString(HistoryFragment.ARG_RANGE, TransactionHistory.RangeFilter.THIS_MONTH.name());
                nav.navigate(R.id.historyFragment, args);
                break;
            case SAVING_DETAIL:
                if (arg != null) {
                    args.putString(SavingDetailFragment.ARG_ACCOUNT_NUMBER, arg);
                    nav.navigate(R.id.saving_graph, args);
                }
                break;
            case LOAN_DETAIL:
                if (arg != null) {
                    args.putString(LoanDetailFragment.ARG_ACCOUNT_NUMBER, arg);
                    nav.navigate(R.id.loan_graph, args);
                }
                break;
            case ACCOUNTS:
                nav.navigate(R.id.tab_accounts);
                break;
            case TRANSFER:
                nav.navigate(R.id.transfer_graph);
                break;
            case PHONE_TOPUP:
                nav.navigate(R.id.utilities_graph);
                nav.navigate(R.id.action_utilities_to_topup);
                break;
            case BILL_PAYMENT:
                nav.navigate(R.id.utilities_graph);
                break;
            case BRANCH_MAP:
                nav.navigate(R.id.branchMapFragment);
                break;
            case UTILITIES:
                nav.navigate(R.id.utilities_graph);
                break;
            case FLIGHT:
                nav.navigate(R.id.utilities_graph);
                nav.navigate(R.id.action_utilities_to_flight);
                break;
            case MOVIE:
                nav.navigate(R.id.utilities_graph);
                nav.navigate(R.id.action_utilities_to_movie);
                break;
            case HOTEL:
                nav.navigate(R.id.utilities_graph);
                nav.navigate(R.id.action_utilities_to_hotel);
                break;
            default:
                break;
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
    }

    @Override
    public void onStop() {
        super.onStop();
        SecureWindow.disable(requireActivity());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
