package com.example.mobilebanking.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentCheckoutBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Quote;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.usecase.PayUtilityUseCase;
import com.example.mobilebanking.feature.authstep.AuthMessages;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.example.mobilebanking.ui.dialog.ListPickerDialog;
import com.example.mobilebanking.ui.util.ArtDrawables;

import java.util.ArrayList;
import java.util.List;

/**
 * Xác nhận đơn hàng (Figma: Xác nhận đơn hàng), dùng chung cho hóa đơn, nạp điện thoại, vé và mua sắm: tóm tắt thứ mua,
 * chọn tài khoản nguồn, tạm tính, phí và tổng. Nêu rõ phương thức xác thực theo BiometricRule rồi sang khuôn mặt (nếu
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
        binding.cardSource.setSelected(true);
        binding.cardSource.setOnClickListener(v -> pickSource());
        binding.btnPay.setOnClickListener(v -> pay());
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
        binding.tvItemTitle.setText(quote.getTitle());
        binding.tvItemPrice.setText(Money.format(quote.getAmount()));
        if (type.isCatalog()) {
            long qty = purchase.request.longParam(UtilityRequest.QTY, 1);
            binding.tvItemSub.setText(getString(R.string.checkout_quantity, (int) qty));
            ViewCompat.setBackgroundTintList(binding.thumb, null);
            binding.thumb.setBackgroundResource(ArtDrawables.of(parseArt(quote.getPayload().get("art"))));
            binding.ivThumbIcon.setVisibility(View.GONE);
        } else {
            binding.tvItemSub.setText(quote.getSubtitle());
            binding.thumb.setBackgroundResource(R.drawable.bg_tile_solid);
            ViewCompat.setBackgroundTintList(binding.thumb, ContextCompat.getColorStateList(requireContext(),
                    tileColor(type)));
            binding.ivThumbIcon.setImageResource(tileIcon(type));
            binding.ivThumbIcon.setVisibility(View.VISIBLE);
        }
        binding.rowSubtotal.setValue(Money.format(quote.getAmount()));
        binding.rowFee.setValue(PayUtilityUseCase.UTILITY_FEE == 0 ? getString(R.string.new_account_fee_free)
                : Money.format(PayUtilityUseCase.UTILITY_FEE));
        binding.rowTotal.setValue(Money.format(Money.sum(quote.getAmount(), PayUtilityUseCase.UTILITY_FEE)));
    }

    private void renderPayment() {
        UtilitiesViewModel.Purchase purchase = viewModel.getPurchase().getValue();
        Account account = viewModel.getSourceAccount().getValue();
        if (purchase == null) {
            return;
        }
        if (account != null) {
            binding.tvSourceName.setText(account.getName());
            binding.tvSourceBalance.setText(getString(R.string.checkout_available, Money.format(account.getBalance())));
        }
        AuthRequirement auth = viewModel.authRequirement();
        boolean biometric = auth != null && auth.biometric;
        binding.tvAuthInfo.setText(AuthMessages.describe(requireContext(), auth));
        long total = Money.sum(purchase.quote.getAmount(), PayUtilityUseCase.UTILITY_FEE);
        binding.btnPay.setText(biometric ? getString(R.string.confirm_button_biometric)
                : getString(R.string.checkout_pay, Money.format(total)));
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
                auth.biometric ? R.id.action_checkout_to_face : R.id.action_checkout_to_smart_otp);
    }

    private static int parseArt(@Nullable String art) {
        try {
            return art == null ? 0 : Integer.parseInt(art);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int tileColor(@NonNull ServiceType type) {
        switch (type) {
            case WATER:
                return R.color.mav_tile_water;
            case PHONE_TOPUP:
                return R.color.mav_tile_phone;
            case ECOMMERCE:
                return R.color.mav_tile_shop;
            default:
                return R.color.mav_tile_electric;
        }
    }

    @DrawableRes
    private static int tileIcon(@NonNull ServiceType type) {
        switch (type) {
            case WATER:
                return R.drawable.ic_droplet;
            case PHONE_TOPUP:
                return R.drawable.ic_smartphone;
            case ECOMMERCE:
                return R.drawable.ic_bag;
            default:
                return R.drawable.ic_zap;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
