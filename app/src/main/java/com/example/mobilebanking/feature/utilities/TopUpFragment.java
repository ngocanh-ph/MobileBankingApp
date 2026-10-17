package com.example.mobilebanking.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentTopupBinding;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.provider.ProviderException;
import com.example.mobilebanking.domain.provider.TopupOptions;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Nạp tiền điện thoại (Figma: Nạp tiền điện thoại): chọn nhà mạng, nhập số điện thoại, chọn mệnh giá; hiện chiết khấu và
 * số tiền thanh toán rồi sang màn Xác nhận. Danh sách nhà mạng và mệnh giá lấy từ nhà cung cấp.
 */
public class TopUpFragment extends UtilityFragment {

    private static final String STATE_CARRIER = "carrier";
    private static final String STATE_DENOMINATION = "denomination";
    private static final int COLUMNS = 3;
    private static final long DEFAULT_DENOMINATION = 100_000L;

    private FragmentTopupBinding binding;
    private UtilitiesViewModel viewModel;
    private TopupOptions options;
    private int carrierIndex;
    private long denomination = DEFAULT_DENOMINATION;
    private final List<View> denominationTiles = new ArrayList<>();
    private final List<Long> tileValues = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTopupBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        options = viewModel.getTopupOptions();
        if (savedInstanceState != null) {
            carrierIndex = savedInstanceState.getInt(STATE_CARRIER, 0);
            denomination = savedInstanceState.getLong(STATE_DENOMINATION, DEFAULT_DENOMINATION);
        }
        buildCarriers();
        buildDenominations();
        FormUtils.clearErrorOnEdit(binding.etPhone, binding.tilPhone);
        binding.btnPay.setOnClickListener(v -> next());
        render();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CARRIER, carrierIndex);
        outState.putLong(STATE_DENOMINATION, denomination);
    }

    private void buildCarriers() {
        List<String> carriers = options.carriers();
        binding.chipCarriers.removeAllViews();
        for (int i = 0; i < carriers.size(); i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipCarriers, false);
            chip.setId(View.generateViewId());
            chip.setText(carrierLabel(carriers.get(i)));
            chip.setTag(i);
            chip.setChecked(i == carrierIndex);
            binding.chipCarriers.addView(chip);
        }
        binding.chipCarriers.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                Chip chip = group.findViewById(ids.get(0));
                if (chip != null && chip.getTag() instanceof Integer) {
                    carrierIndex = (Integer) chip.getTag();
                }
            }
        });
    }

    @StringRes
    private static int carrierName(@NonNull String carrier) {
        switch (carrier) {
            case "VINAPHONE":
                return R.string.topup_carrier_vinaphone;
            case "MOBIFONE":
                return R.string.topup_carrier_mobifone;
            default:
                return R.string.topup_carrier_viettel;
        }
    }

    @NonNull
    private String carrierLabel(@NonNull String carrier) {
        return getString(carrierName(carrier));
    }

    /** Dựng lưới mệnh giá 3 cột: mỗi ô là một lựa chọn, ô đang chọn viền tím. */
    private void buildDenominations() {
        List<Long> values = options.denominations();
        binding.gridDenominations.removeAllViews();
        denominationTiles.clear();
        tileValues.clear();
        LinearLayout row = null;
        for (int i = 0; i < values.size(); i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) {
                    params.topMargin = getResources().getDimensionPixelSize(R.dimen.mav_space_xs);
                }
                binding.gridDenominations.addView(row, params);
            }
            long value = values.get(i);
            View tile = getLayoutInflater().inflate(R.layout.item_denomination, row, false);
            ((TextView) tile.findViewById(R.id.tvDenomination)).setText(Money.formatPlain(value));
            tile.setOnClickListener(v -> {
                denomination = value;
                render();
            });
            row.addView(tile);
            denominationTiles.add(tile);
            tileValues.add(value);
        }
    }

    private void render() {
        for (int i = 0; i < denominationTiles.size(); i++) {
            denominationTiles.get(i).setSelected(tileValues.get(i) == denomination);
        }
        long discount = options.discountFor(denomination);
        long pay = denomination - discount;
        binding.rowDiscount.setValue(Money.format(discount));
        binding.rowPay.setValue(Money.format(pay));
        binding.btnPay.setText(getString(R.string.topup_pay, Money.format(pay)));
    }

    private void next() {
        FormUtils.hideKeyboard(requireActivity());
        String phone = FormUtils.textOf(binding.etPhone).replaceAll("\\s+", "");
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.CARRIER, options.carriers().get(carrierIndex));
        params.put(UtilityRequest.PHONE, phone);
        params.put(UtilityRequest.DENOMINATION, Long.toString(denomination));
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.PHONE_TOPUP, params));
        if (reason == ProviderException.Reason.INVALID_REQUEST) {
            binding.tilPhone.setError(getString(R.string.topup_error_phone));
            return;
        }
        if (reason != null) {
            snack(binding.getRoot(), messageFor(reason));
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_topup_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
