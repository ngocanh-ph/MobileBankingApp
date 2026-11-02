package com.example.mobilebanking.presentation.service.utilities;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.rules.banking.AccountNumberRule;
import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.service.ProviderException;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.presentation.common.util.FormUtils;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentBillPaymentBinding;
import com.example.mobilebanking.domain.model.service.Quote;
import com.example.mobilebanking.domain.model.service.ServiceType;

import java.time.LocalDate;

/**
 * Thanh toán hóa đơn điện và nước dùng chung một màn (Figma: Thanh toán tiền điện): nhập mã khách hàng, tra cứu để
 * thấy khách hàng, kỳ cước, hạn thanh toán và số tiền, rồi sang màn Xác nhận. Loại dịch vụ lấy từ argument.
 */
public class BillPaymentFragment extends UtilityFragment {

    public static final String ARG_SERVICE_TYPE = "serviceType";
    /** Mã khách hàng điền sẵn và tra cứu ngay (mở từ thẻ hóa đơn sắp đến hạn). */
    public static final String ARG_CUSTOMER_CODE = "customerCode";

    private static final long LOOKUP_DEBOUNCE_MS = 600;
    private static final int MIN_CODE_LENGTH = 8;

    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable pendingLookup;

    private FragmentBillPaymentBinding binding;
    private UtilitiesViewModel viewModel;
    private ServiceType type = ServiceType.ELECTRICITY;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBillPaymentBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        String arg = getArguments() == null ? null : getArguments().getString(ARG_SERVICE_TYPE);
        type = ServiceType.WATER.name().equals(arg) ? ServiceType.WATER : ServiceType.ELECTRICITY;
        binding.chipElectric.setChecked(type == ServiceType.ELECTRICITY);
        binding.chipWater.setChecked(type == ServiceType.WATER);
        renderType();
        binding.chipTypes.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            ServiceType selected = ids.get(0) == R.id.chipWater ? ServiceType.WATER : ServiceType.ELECTRICITY;
            if (selected != type) {
                type = selected;
                binding.etCode.setText("");
                viewModel.resetBillLookup();
                renderType();
            }
        });

        // Sửa mã thì kết quả cũ không còn đúng; gõ đủ mã thì tự tra cứu
        FormUtils.onTextChanged(binding.etCode, () -> {
            binding.tilCode.setError(null);
            UtilitiesViewModel.BillLookup current = viewModel.getBillLookup().getValue();
            if (current != null && current.status != UtilitiesViewModel.BillLookup.Status.IDLE) {
                viewModel.resetBillLookup();
            }
            scheduleLookup();
        });
        binding.etCode.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                lookup();
                return true;
            }
            return false;
        });
        String code = getArguments() == null ? null : getArguments().getString(ARG_CUSTOMER_CODE);
        if (code != null && savedInstanceState == null) {
            binding.etCode.setText(code);
        }
        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), this::renderSource);
        binding.btnPay.setOnClickListener(v -> pay());
        viewModel.getBillLookup().observe(getViewLifecycleOwner(), this::render);
    }

    private void renderType() {
        boolean electric = type == ServiceType.ELECTRICITY;
        binding.header.setTitle(getString(R.string.bill_title));
        binding.tilCode.setHelperText(getString(electric
                ? R.string.bill_code_helper_electricity : R.string.bill_code_helper_water));
    }

    private void renderSource(@Nullable com.example.mobilebanking.domain.model.banking.Account account) {
        if (account == null) {
            return;
        }
        binding.etSource.setText(getString(R.string.vnpay_target, account.getName(),
                com.example.mobilebanking.domain.rules.banking.AccountNumberRule.format(account.getNumber())));
        binding.tilSource.setHelperText(getString(R.string.vnpay_balance, Money.format(account.getBalance())));
    }

    /** Đợi người dùng gõ xong một nhịp rồi mới tra cứu khi mã đủ dài. */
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
                viewModel.lookupBill(type, FormUtils.textOf(binding.etCode).trim());
            }
        };
        handler.postDelayed(pendingLookup, LOOKUP_DEBOUNCE_MS);
    }

    private void lookup() {
        FormUtils.hideKeyboard(requireActivity());
        String code = FormUtils.textOf(binding.etCode).trim();
        if (code.isEmpty()) {
            binding.tilCode.setError(getString(R.string.bill_error_empty));
            return;
        }
        viewModel.lookupBill(type, code);
    }

    private void render(@NonNull UtilitiesViewModel.BillLookup state) {
        boolean loading = state.status == UtilitiesViewModel.BillLookup.Status.LOADING;
        boolean found = state.status == UtilitiesViewModel.BillLookup.Status.FOUND && state.quote != null;
        binding.progressLookup.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.cardInfo.setVisibility(found ? View.VISIBLE : View.GONE);
        binding.btnPay.setEnabled(found);
        if (found) {
            Quote quote = state.quote;
            binding.rowCustomer.setValue(quote.getPayload().get("customerName"));
            binding.rowPeriod.setValue(quote.getPayload().get("period"));
            binding.rowDue.setValue(dueDate(quote.getPayload().get("dueDate")));
            binding.rowAmount.setValue(Money.format(quote.getAmount()));
        }
        if (state.status == UtilitiesViewModel.BillLookup.Status.ERROR && state.reason != null) {
            binding.tilCode.setError(errorFor(state.reason));
        }
    }

    @NonNull
    private String dueDate(@Nullable String iso) {
        if (iso == null) {
            return "";
        }
        return com.example.mobilebanking.domain.model.banking.DateUtils.formatDate(LocalDate.parse(iso));
    }

    @NonNull
    private String errorFor(@NonNull com.example.mobilebanking.domain.model.service.ProviderException.Reason reason) {
        switch (reason) {
            case NOT_FOUND:
                return getString(R.string.bill_error_not_found);
            case ALREADY_PAID:
                return getString(R.string.bill_error_paid);
            default:
                return getString(R.string.bill_error_invalid);
        }
    }

    private void pay() {
        UtilitiesViewModel.Purchase purchase = viewModel.getPurchase().getValue();
        UtilitiesViewModel.BillLookup state = viewModel.getBillLookup().getValue();
        if (state == null || state.status != UtilitiesViewModel.BillLookup.Status.FOUND || purchase == null) {
            binding.tilCode.setError(getString(R.string.bill_error_lookup_first));
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_bill_to_checkout);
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
