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
import com.example.mobilebanking.databinding.FragmentCheckoutBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.transaction.Quote;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;
import com.example.mobilebanking.domain.usecase.transaction.PayUtilityUseCase;
import com.example.mobilebanking.presentation.common.dialog.ListPickerDialog;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.auth.step.AuthMessages;
import com.example.mobilebanking.presentation.feature.auth.step.AuthRequirement;

import java.util.ArrayList;
import java.util.List;

/**
 * Xác nhận thanh toán (Figma V3), dùng chung cho hóa đơn, nạp điện thoại, vé và đơn hàng: số tiền, dịch vụ, mã tham
 * chiếu, tài khoản trừ tiền (chạm để đổi) và phí. Nêu rõ phương thức xác thực theo BiometricRule rồi sang khuôn mặt (nếu
 * cần) và Smart OTP của luồng chuyển tiền (dùng chung màn, không sao chép).
 */
public class CheckoutFragment extends UtilityFragment {

    private FragmentCheckoutBinding binding;
    private UtilitiesViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCheckoutBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        if (viewModel.getPurchase().getValue() == null) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(R.id.utilitiesFragment, false));
            return;
        }
        viewModel.getPurchase().observe(getViewLifecycleOwner(), purchase -> {
            if (purchase != null) {
                renderPurchase(purchase);
                renderPayment();
            }
        });
        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), account -> renderPayment());
        viewModel.getCheckingAccounts().observe(getViewLifecycleOwner(), accounts -> renderPayment());
        binding.rowSource.setOnClickListener(v -> pickSource());
        binding.btnPay.setOnClickListener(v -> pay());
        binding.btnCheckoutBack.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        viewModel.getLoadErrors().observe(getViewLifecycleOwner(), event -> {
            String message = event.getContentIfNotHandled();
            if (message != null) {
                snack(binding.getRoot(), message);
            }
        });
    }

    private void renderPurchase(@NonNull UtilitiesViewModel.Purchase purchase) {
        Quote quote = purchase.quote;
        ServiceType type = quote.getServiceType();
        java.util.Map<String, String> payload = quote.getPayload();
        long total = Money.sum(quote.getAmount(), PayUtilityUseCase.UTILITY_FEE);
        binding.tvAmount.setText(Money.format(total));
        binding.rowFee.setValue(PayUtilityUseCase.UTILITY_FEE == 0 ? Money.format(0)
                : Money.format(PayUtilityUseCase.UTILITY_FEE));
        switch (type) {
            case ELECTRICITY:
            case WATER:
                binding.rowService.setValue(getString(type == ServiceType.WATER
                        ? R.string.checkout_service_water : R.string.checkout_service_electricity));
                rows(R.string.checkout_row_customer_code, payload.get(UtilityRequest.CUSTOMER_CODE),
                        R.string.checkout_row_period, getString(R.string.checkout_period_month,
                                String.valueOf(payload.get("period"))));
                break;
            case PHONE_TOPUP:
                binding.rowService.setValue(getString(R.string.checkout_service_topup));
                rows(R.string.checkout_row_phone, payload.get(UtilityRequest.PHONE),
                        R.string.checkout_row_denomination,
                        Money.format(longOf(payload.get(UtilityRequest.DENOMINATION))));
                break;
            case ECOMMERCE:
                binding.rowService.setValue(getString(R.string.checkout_service_order,
                        String.valueOf(payload.get("platformName"))));
                rows(R.string.checkout_row_order_code, payload.get(UtilityRequest.ORDER_CODE),
                        R.string.checkout_row_seller, payload.get("seller"));
                break;
            case FLIGHT:
                if (payload.get(UtilityRequest.RETURN_ITEM_ID) != null) {
                    binding.rowService.setValue(getString(R.string.checkout_service_flight_round));
                    rows(R.string.checkout_row_flight_out, flightLine(payload.get(CatalogItem.FLIGHT_NO),
                            payload.get("date"), payload.get("depart")),
                            R.string.checkout_row_flight_back, flightLine(payload.get("returnFlightNo"),
                            payload.get("returnDate"), payload.get("returnDepart")));
                } else {
                    binding.rowService.setValue(getString(R.string.checkout_service_flight));
                    rows(R.string.checkout_row_flight, flightLine(payload.get(CatalogItem.FLIGHT_NO),
                            payload.get("date"), payload.get("depart")),
                            R.string.checkout_row_route, String.valueOf(payload.get("route")).replace(" - ", " → "));
                }
                break;
            case HOTEL:
                binding.rowService.setValue(getString(R.string.checkout_service_hotel));
                rows(R.string.checkout_row_hotel, quote.getTitle(), R.string.checkout_row_stay, stayLine(payload));
                break;
            case MOVIE:
                binding.rowService.setValue(getString(R.string.checkout_service_movie));
                rows(R.string.checkout_row_movie, quote.getTitle(), R.string.checkout_row_showtime,
                        showtimeLine(payload));
                break;
            default:
                binding.rowService.setValue(getString(type == ServiceType.FLIGHT ? R.string.checkout_service_flight
                        : type == ServiceType.MOVIE ? R.string.checkout_service_movie
                        : R.string.checkout_service_hotel));
                rows(R.string.checkout_row_item, quote.getTitle(), R.string.checkout_row_quantity,
                        String.valueOf(purchase.request.longParam(UtilityRequest.QTY, 1)));
                break;
        }
    }

    private void rows(int labelA, @Nullable String valueA, int labelB, @Nullable String valueB) {
        binding.rowRef.setLabel(getString(labelA));
        binding.rowRef.setValue(valueA == null ? "" : valueA);
        binding.rowDetail.setLabel(getString(labelB));
        binding.rowDetail.setValue(valueB == null ? "" : valueB);
    }

    /** "VN123 · 15/11 06:00". */
    @NonNull
    private String flightLine(@Nullable String number, @Nullable String isoDate, @Nullable String depart) {
        String date = isoDate != null && isoDate.length() >= 10 ? isoDate.substring(8, 10) + "/" + isoDate.substring(5, 7) : "";
        return getString(R.string.checkout_flight_value, String.valueOf(number), date, String.valueOf(depart));
    }

    /** "28/10 → 29/10 · 1 đêm · 1 phòng". */
    @NonNull
    private String stayLine(@NonNull java.util.Map<String, String> payload) {
        String in = payload.get(UtilityRequest.CHECK_IN);
        int nights = (int) longOf(payload.get(UtilityRequest.NIGHTS));
        if (in == null || in.length() < 10) {
            return getString(R.string.checkout_stay_nights_only, Math.max(1, nights));
        }
        java.time.LocalDate start = java.time.LocalDate.parse(in);
        java.time.LocalDate end = start.plusDays(Math.max(1, nights));
        return getString(R.string.checkout_stay_value, shortDate(start), shortDate(end), Math.max(1, nights),
                (int) Math.max(1, longOf(payload.get(UtilityRequest.QTY))));
    }

    @NonNull
    private static String shortDate(@NonNull java.time.LocalDate date) {
        return String.format(java.util.Locale.ROOT, "%02d/%02d", date.getDayOfMonth(), date.getMonthValue());
    }

    /** "20:15 · 28/10 · Ghế E5, E6". */
    @NonNull
    private String showtimeLine(@NonNull java.util.Map<String, String> payload) {
        String date = payload.get("date");
        String dayMonth = date != null && date.length() >= 10 ? date.substring(8, 10) + "/" + date.substring(5, 7) : "";
        String seats = payload.get(UtilityRequest.SEATS);
        return getString(R.string.checkout_showtime_value, String.valueOf(payload.get("time")), dayMonth,
                seats == null ? getString(R.string.checkout_seats_auto) : seats);
    }

    private static long longOf(@Nullable String value) {
        try {
            return value == null ? 0 : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void renderPayment() {
        UtilitiesViewModel.Purchase purchase = viewModel.getPurchase().getValue();
        Account account = viewModel.getSourceAccount().getValue();
        if (purchase == null) {
            return;
        }
        if (account != null) {
            binding.rowSource.setValue(com.example.mobilebanking.domain.rules.AccountNumberRule.format(account.getNumber()));
        }
        AuthRequirement auth = viewModel.authRequirement();
        boolean biometric = auth != null && auth.startsWithFace();
        // Chỉ hiện ghi chú khi cần thêm xác thực khuôn mặt; chỉ cần Smart OTP là bước mặc định nên không ghi chú
        binding.boxAuthInfo.setVisibility(biometric ? View.VISIBLE : View.GONE);
        binding.ivAuthIcon.setImageResource(R.drawable.ic_scan_face);
        if (biometric) {
            binding.tvAuthInfo.setText(AuthMessages.describe(requireContext(), auth));
        }
        long total = Money.sum(purchase.quote.getAmount(), PayUtilityUseCase.UTILITY_FEE);
        binding.btnPay.setText(biometric ? R.string.confirm_button_biometric : R.string.confirm_button_otp);
        boolean insufficient = viewModel.checkAffordable() != null;
        binding.tvError.setVisibility(insufficient ? View.VISIBLE : View.GONE);
        if (insufficient) {
            binding.tvError.setText(getString(R.string.checkout_insufficient, Money.format(total)));
        }
        binding.btnPay.setEnabled(!insufficient && account != null);
    }

    private void pickSource() {
        List<Account> accounts = viewModel.getCheckingAccounts().getValue();
        if (accounts == null || accounts.size() < 2) {
            return;
        }
        List<String> labels = new ArrayList<>();
        for (Account account : accounts) {
            labels.add(getString(R.string.checkout_account_option, account.getName(),
                    Money.format(account.getBalance())));
        }
        ListPickerDialog.show(requireContext(), R.string.checkout_pick_account, labels,
                index -> viewModel.setSourceAccount(accounts.get(index)));
    }

    private void pay() {
        AuthRequirement auth = viewModel.authRequirement();
        if (auth == null || viewModel.checkAffordable() != null) {
            return;
        }
        // Mỗi lần bấm là một lượt xác thực mới (txnId mới), kể cả khi Thử lại sau thất bại
        viewModel.beginAuthentication();
        NavHostFragment.findNavController(this).navigate(
                auth.startsWithFace() ? R.id.action_checkout_to_face : R.id.action_checkout_to_smart_otp);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
