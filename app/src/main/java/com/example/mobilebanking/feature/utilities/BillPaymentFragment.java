package com.example.mobilebanking.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentBillPaymentBinding;
import com.example.mobilebanking.domain.model.Quote;
import com.example.mobilebanking.domain.model.ServiceType;

import java.time.LocalDate;

/**
 * Thanh toán hóa đơn điện và nước dùng chung một màn (Figma: Thanh toán tiền điện): nhập mã khách hàng, tra cứu để
 * thấy khách hàng, kỳ cước, hạn thanh toán và số tiền, rồi sang màn Xác nhận. Loại dịch vụ lấy từ argument.
 */
public class BillPaymentFragment extends UtilityFragment {

    public static final String ARG_SERVICE_TYPE = "serviceType";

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
        boolean electric = type == ServiceType.ELECTRICITY;

        binding.header.setTitle(getString(electric ? R.string.bill_title_electricity : R.string.bill_title_water));
        binding.tvProviderName.setText(electric ? R.string.bill_provider_electricity : R.string.bill_provider_water);
        binding.ivProvider.setImageResource(electric ? R.drawable.ic_zap : R.drawable.ic_droplet);
        ViewCompat.setBackgroundTintList(binding.providerTile, ContextCompat.getColorStateList(requireContext(),
                electric ? R.color.mav_tile_electric : R.color.mav_tile_water));
        binding.tilCode.setHelperText(getString(electric
                ? R.string.bill_code_helper_electricity : R.string.bill_code_helper_water));

        // Sửa mã sau khi đã tra cứu thì kết quả cũ không còn đúng
        FormUtils.onTextChanged(binding.etCode, () -> {
            binding.tilCode.setError(null);
            if (viewModel.getBillLookup().getValue() != null
                    && viewModel.getBillLookup().getValue().status != UtilitiesViewModel.BillLookup.Status.IDLE) {
                viewModel.resetBillLookup();
            }
        });
        binding.btnLookup.setOnClickListener(v -> lookup());
        binding.etCode.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                lookup();
                return true;
            }
            return false;
        });
        binding.btnPay.setOnClickListener(v -> pay());
        viewModel.getBillLookup().observe(getViewLifecycleOwner(), this::render);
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
        binding.btnLookup.setEnabled(!loading);
        binding.btnLookup.setText(loading ? R.string.bill_looking_up : R.string.bill_lookup);
        binding.tvInfoTitle.setVisibility(found ? View.VISIBLE : View.GONE);
        binding.cardInfo.setVisibility(found ? View.VISIBLE : View.GONE);
        binding.btnPay.setEnabled(found);
        if (found) {
            Quote quote = state.quote;
            binding.rowCustomer.setValue(quote.getPayload().get("customerName"));
            binding.rowPeriod.setValue(quote.getPayload().get("period"));
            binding.rowDue.setValue(dueDate(quote.getPayload().get("dueDate")));
            binding.rowAmount.setValue(Money.format(quote.getAmount()));
            binding.btnPay.setText(getString(R.string.bill_pay, Money.format(quote.getAmount())));
        } else {
            binding.btnPay.setText(R.string.utilities_pay_placeholder);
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
        return com.example.mobilebanking.core.DateUtils.formatDate(LocalDate.parse(iso));
    }

    @NonNull
    private String errorFor(@NonNull com.example.mobilebanking.domain.provider.ProviderException.Reason reason) {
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
        binding = null;
    }
}
