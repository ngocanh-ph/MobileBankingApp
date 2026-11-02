package com.example.mobilebanking.presentation.service.utilities;

import com.example.mobilebanking.domain.model.service.UtilityRequest;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.presentation.common.util.FormUtils;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.data.service.MockEcommerceProvider;
import com.example.mobilebanking.databinding.FragmentOrderPaymentBinding;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.service.Quote;
import com.example.mobilebanking.domain.model.service.ProviderException;
import com.example.mobilebanking.domain.rules.banking.AccountNumberRule;

/**
 * Thanh toán đơn hàng (Figma V3): chọn sàn (Shopee, Lazada, Tiki), nhập mã đơn hàng; đủ mã thì tự tra cứu và hiện thông
 * tin đơn, chọn tài khoản nguồn rồi Thanh toán sang màn Xác nhận. Nút chỉ bật khi đã tìm thấy đơn.
 */
public class OrderPaymentFragment extends UtilityFragment {

    private static final long LOOKUP_DEBOUNCE_MS = 600;
    private static final int MIN_CODE_LENGTH = 8;

    private FragmentOrderPaymentBinding binding;
    private UtilitiesViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingLookup;
    private String platform = MockEcommerceProvider.SHOPEE;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOrderPaymentBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        viewModel.resetBillLookup();
        binding.chipPlatforms.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            platform = id == R.id.chipLazada ? MockEcommerceProvider.LAZADA
                    : id == R.id.chipTiki ? MockEcommerceProvider.TIKI : MockEcommerceProvider.SHOPEE;
            viewModel.resetBillLookup();
            scheduleLookup();
        });
        FormUtils.onTextChanged(binding.etCode, () -> {
            binding.tilCode.setError(null);
            UtilitiesViewModel.BillLookup current = viewModel.getBillLookup().getValue();
            if (current != null && current.status != UtilitiesViewModel.BillLookup.Status.IDLE) {
                viewModel.resetBillLookup();
            }
            scheduleLookup();
        });
        binding.btnPay.setOnClickListener(v -> pay());
        viewModel.getBillLookup().observe(getViewLifecycleOwner(), this::render);
        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), this::renderSource);
    }

    private void scheduleLookup() {
        if (pendingLookup != null) {
            handler.removeCallbacks(pendingLookup);
        }
        String code = FormUtils.textOf(binding.etCode).trim();
        if (code.length() < MIN_CODE_LENGTH) {
            return;
        }
        pendingLookup = () -> {
            if (binding != null) {
                FormUtils.hideKeyboard(requireActivity());
                viewModel.lookupOrder(platform, FormUtils.textOf(binding.etCode).trim());
            }
        };
        handler.postDelayed(pendingLookup, LOOKUP_DEBOUNCE_MS);
    }

    private void renderSource(@Nullable Account account) {
        if (account == null) {
            return;
        }
        binding.etSource.setText(getString(R.string.vnpay_target, account.getName(),
                AccountNumberRule.format(account.getNumber())));
        binding.tilSource.setHelperText(getString(R.string.vnpay_balance, Money.format(account.getBalance())));
    }

    private void render(@NonNull UtilitiesViewModel.BillLookup state) {
        boolean loading = state.status == UtilitiesViewModel.BillLookup.Status.LOADING;
        boolean found = state.status == UtilitiesViewModel.BillLookup.Status.FOUND && state.quote != null;
        binding.progressLookup.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.cardInfo.setVisibility(found ? View.VISIBLE : View.GONE);
        binding.btnPay.setEnabled(found);
        if (found) {
            Quote quote = state.quote;
            binding.rowPlatform.setValue(quote.getPayload().get("platformName"));
            binding.rowSeller.setValue(quote.getPayload().get("seller"));
            binding.rowCode.setValue(quote.getPayload().get(com.example.mobilebanking.domain.model.service.UtilityRequest.ORDER_CODE));
            binding.rowAmount.setValue(Money.format(quote.getAmount()));
        }
        if (state.status == UtilitiesViewModel.BillLookup.Status.ERROR && state.reason != null) {
            binding.tilCode.setError(errorFor(state.reason));
        }
    }

    @NonNull
    private String errorFor(@NonNull ProviderException.Reason reason) {
        switch (reason) {
            case NOT_FOUND:
                return getString(R.string.order_error_not_found);
            case ALREADY_PAID:
                return getString(R.string.order_error_paid);
            default:
                return getString(R.string.order_error_invalid);
        }
    }

    private void pay() {
        UtilitiesViewModel.Purchase purchase = viewModel.getPurchase().getValue();
        UtilitiesViewModel.BillLookup state = viewModel.getBillLookup().getValue();
        if (state == null || state.status != UtilitiesViewModel.BillLookup.Status.FOUND || purchase == null) {
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_order_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingLookup != null) {
            handler.removeCallbacks(pendingLookup);
        }
        binding = null;
    }
}
