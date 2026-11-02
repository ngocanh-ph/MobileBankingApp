package com.example.mobilebanking.presentation.banking.home;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentHomeBinding;
import com.example.mobilebanking.databinding.ItemHomeRowBinding;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.service.ServiceType;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.presentation.banking.account.AccountNavigator;
import com.example.mobilebanking.presentation.common.dialog.LogoutConfirmDialog;
import com.google.android.material.snackbar.Snackbar;

import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/**
 * Trang chủ (Figma V3): ảnh hero có lời chào theo giờ, tài khoản chính cùng nút Nạp tiền và Chuyển tiền,
 * danh sách tài khoản của tôi, lưới 7 tiện ích, khối Hỗ trợ 24/7 và lối vào Chi nhánh gần nhất.
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private boolean balanceHidden;
    private long primaryBalance;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        // Ảnh hero tràn lên status bar nên chỉ nội dung hero nhận inset trên; thân trang nhận inset dưới
        SystemBars.applyInsetsPadding(binding.heroContent, true, false);
        SystemBars.applyInsetsPadding(binding.homeBody, false, true);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(HomeViewModel.class);
        User user = viewModel.getUser();
        if (user == null) {
            // Phiên đã mất (tiến trình bị hệ thống hủy): về Login
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
            return;
        }
        balanceHidden = savedInstanceState != null && savedInstanceState.getBoolean("balanceHidden");
        binding.tvGreeting.setText(greeting());
        binding.tvName.setText(user.getDisplayName().toUpperCase(Locale.ROOT));

        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            ServiceLocator.authRepository().logout();
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
        }));
        binding.btnToggleBalance.setOnClickListener(v -> {
            balanceHidden = !balanceHidden;
            renderBalance();
        });
        binding.btnDeposit.setOnClickListener(v ->
                openUtility("vnpay"));
        binding.btnTransfer.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.transfer_graph));
        binding.sectionAccounts.setOnActionClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.tab_accounts));
        binding.sectionUtilities.setOnActionClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.utilities_graph));
        binding.btnChat.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.chatFragment));
        bindBranchRow();
        bindUtilityTiles();

        viewModel.getAccounts().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR && resource.message != null) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            } else if (resource.status == Resource.Status.SUCCESS) {
                List<Account> data = resource.data;
                boolean empty = data == null || data.isEmpty();
                binding.tvNoAccount.setVisibility(empty ? View.VISIBLE : View.GONE);
                binding.groupPrimary.setVisibility(empty ? View.GONE : View.VISIBLE);
                renderAccountRows(data);
            }
        });
        viewModel.getPrimaryAccount().observe(getViewLifecycleOwner(), account -> {
            if (account != null) {
                binding.tvPrimaryNumber.setText(account.getFormattedNumber());
                primaryBalance = account.getBalance();
                renderBalance();
            }
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("balanceHidden", balanceHidden);
    }

    @Override
    public void onStart() {
        super.onStart();
        // Ảnh hero tối ở phía trên: icon status bar màu sáng
        SystemBars.setLightStatusBar(requireActivity(), false);
    }

    @Override
    public void onStop() {
        super.onStop();
        SystemBars.setLightStatusBar(requireActivity(), true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private String greeting() {
        int hour = LocalTime.now().getHour();
        if (hour < 11) {
            return getString(R.string.home_greeting_morning);
        }
        return getString(hour < 18 ? R.string.home_greeting_afternoon : R.string.home_greeting_evening);
    }

    private void renderBalance() {
        binding.tvBalance.setText(balanceHidden ? "••••••••" : Money.format(primaryBalance));
        binding.btnToggleBalance.setImageResource(balanceHidden ? R.drawable.ic_eye_off : R.drawable.ic_eye);
    }

    /** Mỗi tài khoản một hàng: thanh toán, tiết kiệm, khoản vay; bấm mở màn chi tiết đúng loại. */
    private void renderAccountRows(@Nullable List<Account> accounts) {
        binding.accountsContainer.removeAllViews();
        if (accounts == null) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (AccountType type : new AccountType[] {AccountType.CHECKING, AccountType.SAVING, AccountType.MORTGAGE}) {
            for (Account account : accounts) {
                if (account.getType() != type) {
                    continue;
                }
                ItemHomeRowBinding row = ItemHomeRowBinding.inflate(inflater, binding.accountsContainer, false);
                bindAccountRow(row, account);
                ((ViewGroup.MarginLayoutParams) row.getRoot().getLayoutParams()).bottomMargin =
                        getResources().getDimensionPixelSize(R.dimen.mav_space_sm);
                row.getRoot().setOnClickListener(v -> AccountNavigator.open(this, account));
                binding.accountsContainer.addView(row.getRoot());
            }
        }
    }

    private void bindAccountRow(@NonNull ItemHomeRowBinding row, @NonNull Account account) {
        @DrawableRes int icon;
        String title;
        String subtitle;
        switch (account.getType()) {
            case SAVING:
                icon = R.drawable.ic_trending_up;
                title = getString(R.string.home_row_saving);
                Double rate = account.getAnnualRatePercent();
                subtitle = rate == null ? account.getFormattedNumber()
                        : getString(R.string.account_row_saving_rate, trimRate(rate));
                break;
            case MORTGAGE:
                icon = R.drawable.ic_building;
                title = getString(R.string.home_row_loan);
                Long due = account.getNextDueAmount();
                subtitle = due == null ? account.getFormattedNumber()
                        : getString(R.string.account_row_mortgage_next_due, Money.format(due));
                break;
            default:
                icon = R.drawable.ic_wallet;
                title = getString(R.string.home_row_checking);
                subtitle = account.getFormattedNumber();
                break;
        }
        ((ImageView) row.ivIcon).setImageResource(icon);
        ((TextView) row.tvTitle).setText(title);
        ((TextView) row.tvSubtitle).setText(subtitle);
        row.tvRight.setText(Money.format(account.getBalance()));
        row.tvRight.setVisibility(View.VISIBLE);
        row.ivChevron.setVisibility(View.GONE);
    }

    private static String trimRate(double rate) {
        return rate == Math.floor(rate) ? String.valueOf((long) rate) : String.format(Locale.US, "%.1f", rate);
    }

    private void bindBranchRow() {
        ItemHomeRowBinding row = ItemHomeRowBinding.bind(binding.rowBranch.getRoot());
        row.ivIcon.setImageResource(R.drawable.ic_map_pin);
        row.tvTitle.setText(R.string.home_branch_title);
        row.tvSubtitle.setText(R.string.home_branch_sub);
        row.getRoot().setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.branchMapFragment));
    }

    private void bindUtilityTiles() {
        binding.tileElectric.setOnClickListener(v -> openBill(ServiceType.ELECTRICITY));
        binding.tileWater.setOnClickListener(v -> openBill(ServiceType.WATER));
        binding.tilePhone.setOnClickListener(v -> openUtility("topup"));
        binding.tileFlight.setOnClickListener(v -> openUtility("flight"));
        binding.tileMovie.setOnClickListener(v -> openUtility("movie"));
        binding.tileHotel.setOnClickListener(v -> openUtility("hotel"));
        binding.tileShop.setOnClickListener(v -> openUtility("order"));
    }

    /**
     * Mở thẳng một màn trong utilities_graph. Màn nằm trong đồ thị con nên navigate(id) từ Home không tìm thấy; đi qua
     * deep link nội bộ (mavbank://utilities/...) thì NavController dựng cả đồ thị cha, ViewModel dùng chung vẫn có.
     */
    private void openUtility(@NonNull String path) {
        NavHostFragment.findNavController(this).navigate(Uri.parse("mavbank://utilities/" + path));
    }

    private void openBill(@NonNull ServiceType type) {
        openUtility("bill/" + type.name());
    }
}
