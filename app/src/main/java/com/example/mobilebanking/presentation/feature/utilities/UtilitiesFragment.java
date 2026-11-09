package com.example.mobilebanking.presentation.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentUtilitiesBinding;
import com.example.mobilebanking.domain.model.transaction.Quote;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.bill.BillPaymentFragment;

/**
 * Màn Tiện ích (Figma V3): thẻ hóa đơn điện sắp đến hạn, lưới Thanh toán (điện, nước, nạp điện thoại, đơn hàng) và
 * nhóm Đặt vé (vé xem phim, khách sạn, vé máy bay). Mở từ mục Tiện ích ở thanh nav.
 */
public class UtilitiesFragment extends UtilityFragment {

    private FragmentUtilitiesBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentUtilitiesBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        UtilitiesViewModel viewModel = utilitiesViewModel();
        // Về màn gốc là bắt đầu lại: bỏ kết quả tra cứu hóa đơn cũ
        viewModel.resetBillLookup();

        binding.tileElectric.setOnClickListener(v -> openBill(ServiceType.ELECTRICITY, null));
        binding.tileWater.setOnClickListener(v -> openBill(ServiceType.WATER, null));
        binding.tilePhone.setOnClickListener(v -> go(R.id.action_utilities_to_topup));
        binding.tileShop.setOnClickListener(v -> go(R.id.action_utilities_to_order));
        binding.cardMovie.setOnClickListener(v -> go(R.id.action_utilities_to_movie));
        binding.cardHotel.setOnClickListener(v -> go(R.id.action_utilities_to_hotel));
        binding.rowFlight.setOnClickListener(v -> go(R.id.action_utilities_to_flight));

        viewModel.getDueBill().observe(getViewLifecycleOwner(), this::renderDueBill);
        viewModel.loadDueBill();
    }

    private void go(int actionId) {
        NavHostFragment.findNavController(this).navigate(actionId);
    }

    private void openBill(@NonNull ServiceType type, @Nullable String customerCode) {
        Bundle args = new Bundle();
        args.putString(BillPaymentFragment.ARG_SERVICE_TYPE, type.name());
        if (customerCode != null) {
            args.putString(BillPaymentFragment.ARG_CUSTOMER_CODE, customerCode);
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_utilities_to_bill, args);
    }

    /** Thẻ "sắp đến hạn": ngày hạn, kỳ cước và số tiền lấy từ báo giá hóa đơn điện của khách mẫu. */
    private void renderDueBill(@Nullable Quote quote) {
        if (binding == null) {
            return;
        }
        if (quote == null) {
            binding.cardDueBill.setVisibility(View.GONE);
            return;
        }
        String due = quote.getPayload().get("dueDate");
        String period = quote.getPayload().get("period");
        binding.tvDueLabel.setText(getString(R.string.utilities_due_label, dueShort(due)));
        binding.tvDueTitle.setText(getString(R.string.utilities_due_title, monthOf(period)));
        binding.tvDueAmount.setText(Money.format(quote.getAmount()));
        binding.btnPayDue.setOnClickListener(v -> openBill(ServiceType.ELECTRICITY,
                quote.getPayload().get(UtilityRequest.CUSTOMER_CODE)));
        binding.cardDueBill.setVisibility(View.VISIBLE);
    }

    /** "2026-11-05" thành "05/11". */
    @NonNull
    private static String dueShort(@Nullable String iso) {
        if (iso == null || iso.length() < 10) {
            return "";
        }
        return iso.substring(8, 10) + "/" + iso.substring(5, 7);
    }

    /** "10/2026" thành 10; không đọc được thì 0. */
    private static int monthOf(@Nullable String period) {
        try {
            return period == null ? 0 : Integer.parseInt(period.substring(0, period.indexOf('/')));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
