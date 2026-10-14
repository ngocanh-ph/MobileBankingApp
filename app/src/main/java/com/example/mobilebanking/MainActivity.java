package com.example.mobilebanking;

import android.os.Bundle;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.databinding.ActivityMainBinding;
import com.example.mobilebanking.feature.placeholder.PlaceholderFragment;
import com.example.mobilebanking.ui.components.BottomNavView;

/**
 * Single Activity: NavHostFragment (res/navigation/nav_graph.xml) và thanh BottomNav dùng chung.
 * Thanh nav chỉ hiện ở 4 màn tab (Trang chủ, Tài khoản, Thống kê, Cá nhân). Mỗi tab là một nested
 * graph nên Navigation Component giữ riêng back stack và trạng thái từng tab khi chuyển qua lại.
 * Mỗi Fragment tự xử lý inset của thanh hệ thống (core/ui/SystemBars).
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Thanh nav nổi phía trên thanh điều hướng hệ thống
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNav, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ((ViewGroup.MarginLayoutParams) v.getLayoutParams()).bottomMargin = bars.bottom;
            v.requestLayout();
            return insets;
        });

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        navController = host.getNavController();
        navController.addOnDestinationChangedListener((controller, destination, arguments) ->
                onDestinationChanged(destination));

        binding.bottomNav.setOnTabSelectedListener(this::onTabSelected);
        binding.bottomNav.setOnTransferClickListener(v ->
                openPlaceholder(getString(R.string.placeholder_title_transfer)));
    }

    private void onDestinationChanged(@NonNull NavDestination destination) {
        boolean showNav = isTabRoot(destination.getId());
        binding.bottomNav.setVisibility(showNav ? android.view.View.VISIBLE : android.view.View.GONE);
        BottomNavView.Tab tab = tabOf(destination);
        if (tab != null) {
            binding.bottomNav.setActiveTab(tab);
        }
    }

    /** Chỉ 4 màn gốc của tab mới hiện thanh nav (khớp Figma: màn chi tiết, thông báo không có nav). */
    private static boolean isTabRoot(int destinationId) {
        return destinationId == R.id.homeFragment || destinationId == R.id.accountListFragment
                || destinationId == R.id.statsFragment || destinationId == R.id.profileFragment;
    }

    @Nullable
    private static BottomNavView.Tab tabOf(@NonNull NavDestination destination) {
        for (NavDestination node = destination; node != null; node = node.getParent()) {
            int id = node.getId();
            if (id == R.id.tab_home) {
                return BottomNavView.Tab.HOME;
            } else if (id == R.id.tab_accounts) {
                return BottomNavView.Tab.ACCOUNTS;
            } else if (id == R.id.tab_stats) {
                return BottomNavView.Tab.STATS;
            } else if (id == R.id.tab_profile) {
                return BottomNavView.Tab.PROFILE;
            }
        }
        return null;
    }

    private void onTabSelected(@NonNull BottomNavView.Tab tab) {
        int graphId;
        switch (tab) {
            case ACCOUNTS:
                graphId = R.id.tab_accounts;
                break;
            case STATS:
                graphId = R.id.tab_stats;
                break;
            case PROFILE:
                graphId = R.id.tab_profile;
                break;
            default:
                graphId = R.id.tab_home;
                break;
        }
        // Về tab Trang chủ làm gốc, lưu trạng thái tab đang rời và khôi phục tab sắp tới
        NavOptions options = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setRestoreState(true)
                .setPopUpTo(R.id.tab_home, false, true)
                .build();
        navController.navigate(graphId, null, options);
    }

    /** FAB Chuyển tiền và các mục chưa làm tạm dẫn tới màn "Sẽ có ở khối sau". */
    private void openPlaceholder(@NonNull String title) {
        navController.navigate(R.id.action_global_placeholder, PlaceholderFragment.args(title, true));
    }
}
