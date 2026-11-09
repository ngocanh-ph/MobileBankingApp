package com.example.mobilebanking.presentation.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentOfficerHomeBinding;
import com.example.mobilebanking.databinding.ItemOfficerProfileBinding;
import com.example.mobilebanking.databinding.ItemOfficerTileBinding;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.presentation.common.dialog.LogoutConfirmDialog;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import android.widget.LinearLayout;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.navigation.NavController;

import java.util.Locale;

/**
 * Tổng quan của cán bộ (Figma: Officer · Tổng quan): số liệu hôm nay, bốn lối tắt nghiệp vụ và khách hàng gần đây.
 * Cán bộ đăng nhập vào đây, không vào Home của khách hàng.
 */
public class OfficerHomeFragment extends OfficerFragment {

    private FragmentOfficerHomeBinding binding;
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOfficerHomeBinding.inflate(inflater, container, false);
        // Hero nằm dưới status bar (inset trên cộng vào padding của khung hero); thân trang nhận inset dưới
        SystemBars.applyInsetsPadding(binding.header, true, false);
        SystemBars.applyInsetsPadding(binding.officerBody, false, true);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OfficerViewModel viewModel = officerViewModel();
        User officer = ServiceLocator.authRepository().getCurrentUser();
        binding.tvOfficerName.setText(officer == null ? "" : officer.getDisplayName().toUpperCase(Locale.ROOT));
        bindCode(officer);
        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            ServiceLocator.authRepository().logout();
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
        }));
        NavController nav = NavHostFragment.findNavController(this);
        // Lưới 2 cột (Figma: Officer · Tổng quan, bố cục 2×3 + 1): sáu nghiệp vụ, rồi thanh Hồ sơ nổi bật ở dưới
        addTile(R.drawable.ic_users, R.string.officer_row_create_title, () -> {
            viewModel.resetCustomerFlow();
            nav.navigate(R.id.action_officer_home_to_create_customer);
        });
        addTile(R.drawable.ic_search, R.string.officer_row_lookup_title,
                () -> nav.navigate(R.id.action_officer_home_to_lookup));
        addTile(R.drawable.ic_wallet, R.string.officer_row_account_title, () -> {
            viewModel.selectCustomer(null);
            nav.navigate(R.id.action_officer_home_to_open_account);
        });
        addTile(R.drawable.ic_receive, R.string.officer_row_cash_title, () -> {
            viewModel.selectCustomer(null);
            nav.navigate(R.id.action_officer_home_to_cash_deposit);
        });
        addTile(R.drawable.ic_building, R.string.officer_row_loan_title, () -> {
            viewModel.selectCustomer(null);
            nav.navigate(R.id.action_officer_home_to_mortgage);
        });
        addTile(R.drawable.ic_percent, R.string.officer_row_rates_title,
                () -> nav.navigate(R.id.action_officer_home_to_rates));
        closeTileRow();
        ItemOfficerProfileBinding profile = ItemOfficerProfileBinding.inflate(getLayoutInflater(),
                binding.listActions, false);
        profile.getRoot().setOnClickListener(v -> nav.navigate(R.id.action_officer_home_to_profile));
        binding.listActions.addView(profile.getRoot());
    }

    /** Hàng đang ghép: đủ hai ô thì sang hàng mới. */
    @Nullable
    private LinearLayout tileRow;

    private void addTile(@DrawableRes int icon, @StringRes int title, @NonNull Runnable onClick) {
        if (tileRow == null || tileRow.getChildCount() == 2) {
            tileRow = new LinearLayout(requireContext());
            tileRow.setOrientation(LinearLayout.HORIZONTAL);
            tileRow.setBaselineAligned(false);
            // Mỗi hàng chia đều chiều cao còn lại của màn hình (có chiều cao tối thiểu để nhỏ thì cuộn)
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            rowParams.topMargin = binding.listActions.getChildCount() == 0 ? 0
                    : getResources().getDimensionPixelSize(R.dimen.mav_space_md);
            binding.listActions.addView(tileRow, rowParams);
        }
        ItemOfficerTileBinding tile = ItemOfficerTileBinding.inflate(getLayoutInflater(), tileRow, false);
        tile.ivIcon.setImageResource(icon);
        tile.tvTitle.setText(title);
        tile.getRoot().setOnClickListener(v -> onClick.run());
        if (tileRow.getChildCount() == 1) {
            ((LinearLayout.LayoutParams) tile.getRoot().getLayoutParams()).setMarginStart(
                    getResources().getDimensionPixelSize(R.dimen.mav_space_md));
        }
        tileRow.addView(tile.getRoot());
    }

    /** Hàng cuối chỉ có một ô thì thêm khoảng trống để ô không giãn hết chiều ngang. */
    private void closeTileRow() {
        if (tileRow != null && tileRow.getChildCount() == 1) {
            View filler = new View(requireContext());
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 0, 1f);
            p.setMarginStart(getResources().getDimensionPixelSize(R.dimen.mav_space_md));
            tileRow.addView(filler, p);
        }
        tileRow = null;
    }

    /** "Mã nhân viên: 00128 · CN Tân Hưng"; ẩn khi cán bộ chưa được cấp mã. */
    private void bindCode(@Nullable User officer) {
        String code = officer == null ? null : officer.getEmployeeCode();
        String branch = officer == null ? null : officer.getBranchName();
        if (code == null) {
            binding.tvOfficerCode.setVisibility(View.GONE);
            return;
        }
        binding.tvOfficerCode.setText(branch == null ? getString(R.string.officer_home_code_only, code)
                : getString(R.string.officer_home_code_branch, code, branch));
    }

    @Override
    public void onStart() {
        super.onStart();
        // Hero nằm dưới status bar, phía trên là nền sáng: icon status bar màu tối
        SystemBars.setLightStatusBar(requireActivity(), true);
        // Ảnh đại diện có thể vừa đổi ở Hồ sơ của tôi: đọc lại mỗi lần vào Tổng quan
        User officer = ServiceLocator.authRepository().getCurrentUser();
        if (officer != null && binding != null) {
            com.example.mobilebanking.presentation.feature.profile.AvatarStore.bind(requireContext(), officer.getId(),
                    new java.lang.ref.WeakReference<>(binding.ivAvatar));
        }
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
}
