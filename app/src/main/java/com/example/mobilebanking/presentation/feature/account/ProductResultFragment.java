package com.example.mobilebanking.presentation.feature.account;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.databinding.FragmentProductResultBinding;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.presentation.common.component.InfoRowView;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.transfer.TransferFailureMessages;

/**
 * Kết quả trả nợ hoặc tất toán trước hạn (dùng chung cho saving_graph và loan_graph): thành công hiện số tiền, mã
 * tham chiếu, thời gian và số dư; thất bại hiện lý do. Về Trang chủ hoặc quay lại màn chi tiết (đã tự cập nhật).
 */
public class ProductResultFragment extends Fragment {

    private FragmentProductResultBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProductResultBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        NavController nav = NavHostFragment.findNavController(this);
        NavDestination destination = nav.getCurrentDestination();
        int graphId = destination == null || destination.getParent() == null ? 0 : destination.getParent().getId();
        ProductActionViewModel viewModel = new ViewModelProvider(nav.getViewModelStoreOwner(graphId),
                ServiceLocator.viewModelFactory()).get(ProductActionViewModel.class);
        ProductActionViewModel.Result result = viewModel.getLastResult().getValue();
        if (result == null) {
            view.post(() -> goHome(nav));
            return;
        }
        // Giao dịch đã xong: Back về màn chi tiết, không quay lại màn OTP
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        backToDetail(nav, graphId);
                    }
                });
        if (result.isSuccess() && result.transaction != null) {
            showSuccess(result);
        } else {
            showFailure(result.failure == null ? TransferFailure.SYSTEM_ERROR : result.failure);
        }
        binding.btnPrimary.setOnClickListener(v -> goHome(nav));
        binding.btnSecondary.setOnClickListener(v -> backToDetail(nav, graphId));
    }

    private void showSuccess(@NonNull ProductActionViewModel.Result result) {
        Transaction tx = result.transaction;
        boolean repay = result.kind == ProductActionViewModel.Kind.REPAY;
        boolean open = result.kind == ProductActionViewModel.Kind.OPEN_SAVING;
        binding.tvTitle.setText(repay ? R.string.product_result_repay_ok
                : open ? R.string.product_result_open_ok
                : result.kind == ProductActionViewModel.Kind.PARTIAL_WITHDRAW ? R.string.product_result_partial_ok
                : R.string.product_result_early_ok);
        if (open && result.openedNumber != null) {
            addRow(R.string.open_saving_result_number, AccountNumberRule.format(result.openedNumber));
        }
        binding.tvAmount.setText(Money.format(tx.getAmount()));
        binding.tvMessage.setVisibility(View.GONE);
        addRow(R.string.product_result_ref, tx.getRefCode() == null ? "—" : tx.getRefCode());
        addRow(R.string.product_result_time, getString(R.string.success_time, DateUtils.formatTime(tx.getCreatedAt()),
                DateUtils.formatDate(tx.getCreatedAt())));
        Long balance = tx.getDirection() == Transaction.Direction.IN ? tx.getToBalanceAfter()
                : tx.getFromBalanceAfter();
        if (balance != null) {
            addRow(R.string.product_result_balance, Money.format(balance));
        }
        binding.btnSecondary.setVisibility(View.VISIBLE);
        if (open) {
            binding.btnSecondary.setText(R.string.product_result_view_accounts);
        }
    }

    private void showFailure(@NonNull TransferFailure failure) {
        binding.resultOuter.setBackgroundResource(R.drawable.bg_circle_danger);
        binding.resultInner.setBackgroundResource(R.drawable.bg_circle_state_danger);
        binding.ivResult.setImageResource(R.drawable.ic_x);
        binding.tvTitle.setText(R.string.product_result_fail);
        binding.tvAmount.setVisibility(View.GONE);
        binding.tvMessage.setText(TransferFailureMessages.message(failure));
        binding.tvMessage.setTextColor(ContextCompat.getColor(requireContext(), R.color.mav_text_secondary));
        binding.rowsContainer.setVisibility(View.GONE);
        binding.btnSecondary.setVisibility(View.VISIBLE);
    }

    private void addRow(@StringRes int label, @NonNull String value) {
        InfoRowView row = new InfoRowView(requireContext());
        row.setLabel(getString(label));
        row.setValue(value);
        binding.rowsContainer.addView(row, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void goHome(@NonNull NavController nav) {
        if (!nav.popBackStack(R.id.homeFragment, false)) {
            nav.navigate(R.id.tab_home);
        }
    }

    private void backToDetail(@NonNull NavController nav, int graphId) {
        ProductActionViewModel.Result last = lastResult(nav, graphId);
        if (last != null && last.kind == ProductActionViewModel.Kind.OPEN_SAVING) {
            // Mở sổ: không có màn chi tiết để quay lại, về danh sách tài khoản (đã tự cập nhật)
            if (!nav.popBackStack(R.id.accountListFragment, false)) {
                goHome(nav);
            }
            return;
        }
        int detail = graphId == R.id.saving_graph ? R.id.savingDetailFragment : R.id.loanDetailFragment;
        if (!nav.popBackStack(detail, false)) {
            goHome(nav);
        }
    }

    @Nullable
    private ProductActionViewModel.Result lastResult(@NonNull NavController nav, int graphId) {
        return new ViewModelProvider(nav.getViewModelStoreOwner(graphId), ServiceLocator.viewModelFactory())
                .get(ProductActionViewModel.class).getLastResult().getValue();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
