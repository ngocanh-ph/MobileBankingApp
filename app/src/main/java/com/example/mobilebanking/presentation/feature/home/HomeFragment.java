package com.example.mobilebanking.presentation.feature.home;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentHomeBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/**
 * Trang chủ (Figma V3): ảnh hero có lời chào theo giờ, chuông thông báo (chấm đỏ khi còn thông báo chưa đọc), tài khoản
 * thanh toán chính (số dư được ẩn; bấm mũi tên để xem danh sách tài khoản) cùng nút Tài khoản (mở danh sách tài khoản, nạp tiền ở chi tiết tài khoản) và Chuyển tiền, lưới 8 tiện
 * ích (có ô Bản đồ) và khối Hỗ trợ 24/7.
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        // Hero nằm dưới status bar: inset trên được cộng vào margin của thẻ hero (không đè lên giờ, pin, wifi)
        final ViewGroup.MarginLayoutParams heroLp = (ViewGroup.MarginLayoutParams) binding.hero.getLayoutParams();
        final int heroBaseTop = heroLp.topMargin;
        ViewCompat.setOnApplyWindowInsetsListener(binding.hero, (v, insets) -> {
            int statusTop = insets.getInsets(
                    WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout()).top;
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            if (lp.topMargin != heroBaseTop + statusTop) {
                lp.topMargin = heroBaseTop + statusTop;
                v.setLayoutParams(lp);
            }
            return insets;
        });
        // Nội dung trong hero chỉ cần inset hai bên; thân trang nhận inset dưới
        SystemBars.applyInsetsPadding(binding.heroContent, false, false);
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
        binding.tvGreeting.setText(greeting());
        binding.tvName.setText(user.getDisplayName().toUpperCase(Locale.ROOT));

        binding.btnNotifications.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_home_to_notifications));
        binding.rowPrimaryAccount.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.tab_accounts));
        binding.btnAccounts.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.tab_accounts));
        binding.btnTransfer.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.transfer_graph));
        binding.sectionUtilities.setOnActionClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.utilities_graph));
        binding.btnChat.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.chatFragment));
        bindUtilityTiles();

        viewModel.getAccounts().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.ERROR && resource.message != null) {
                MavToast.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            } else if (resource.status == Resource.Status.SUCCESS) {
                List<Account> data = resource.data;
                boolean empty = data == null || data.isEmpty();
                binding.tvNoAccount.setVisibility(empty ? View.VISIBLE : View.GONE);
                binding.groupPrimary.setVisibility(empty ? View.GONE : View.VISIBLE);
            }
        });
        viewModel.getPrimaryAccount().observe(getViewLifecycleOwner(), account -> {
            if (account != null) {
                binding.tvPrimaryNumber.setText(account.getFormattedNumber());
            }
        });
        viewModel.getUnreadCount().observe(getViewLifecycleOwner(), count ->
                binding.dotUnread.setVisibility(count != null && count > 0 ? View.VISIBLE : View.GONE));
    }

    @Override
    public void onStart() {
        super.onStart();
        // Hero đã nằm dưới status bar, phía trên là nền sáng: icon status bar màu tối
        SystemBars.setLightStatusBar(requireActivity(), true);
        // Ảnh đại diện có thể vừa đổi ở màn Cá nhân: đọc lại mỗi lần vào Trang chủ
        User user = viewModel == null ? null : viewModel.getUser();
        if (user != null && binding != null) {
            com.example.mobilebanking.presentation.feature.profile.AvatarStore.bind(requireContext(), user.getId(),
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

    private String greeting() {
        int hour = LocalTime.now().getHour();
        if (hour < 11) {
            return getString(R.string.home_greeting_morning);
        }
        return getString(hour < 18 ? R.string.home_greeting_afternoon : R.string.home_greeting_evening);
    }

    private void bindUtilityTiles() {
        binding.tileElectric.setOnClickListener(v -> openBill(ServiceType.ELECTRICITY));
        binding.tileWater.setOnClickListener(v -> openBill(ServiceType.WATER));
        binding.tilePhone.setOnClickListener(v -> openUtility("topup"));
        binding.tileFlight.setOnClickListener(v -> openUtility("flight"));
        binding.tileMovie.setOnClickListener(v -> openUtility("movie"));
        binding.tileHotel.setOnClickListener(v -> openUtility("hotel"));
        binding.tileShop.setOnClickListener(v -> openUtility("order"));
        binding.tileMap.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.branchMapFragment));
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
