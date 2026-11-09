package com.example.mobilebanking.app;

import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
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

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ActivityMainBinding;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.presentation.common.component.BottomNavView;
import com.example.mobilebanking.presentation.feature.auth.AppLock;

/**
 * Single Activity: NavHostFragment (res/navigation/nav_graph.xml) và thanh BottomNav dùng chung.
 * Thanh nav chỉ hiện ở 4 màn tab (Trang chủ, Tài khoản, Thống kê, Cá nhân). Mỗi tab là một nested
 * graph nên Navigation Component giữ riêng back stack và trạng thái từng tab khi chuyển qua lại.
 * Mỗi Fragment tự xử lý inset của thanh hệ thống (core/ui/SystemBars).
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;
    private AppLock appLock;
    private final OnBackPressedCallback backToHome = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            binding.bottomNav.setActiveTab(BottomNavView.Tab.HOME);
            onTabSelected(BottomNavView.Tab.HOME);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Thanh nav dính đáy, nền tím kéo xuống dưới thanh điều hướng hệ thống
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNav, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        navController = host.getNavController();
        // Back ở gốc một tab khác Trang chủ thì về Trang chủ (ở Trang chủ thì thoát app như mặc định)
        getOnBackPressedDispatcher().addCallback(this, backToHome);
        backToHome.setEnabled(false);
        navController.addOnDestinationChangedListener((controller, destination, arguments) ->
                onDestinationChanged(destination));

        appLock = new AppLock(this, binding.getRoot(), () -> navController.navigate(R.id.action_global_logout));
        binding.bottomNav.setOnTabSelectedListener(this::onTabSelected);
        // Nút giữa: nạp tiền qua VNPay (deep link nội bộ vì màn nằm trong utilities_graph)
        binding.bottomNav.setOnVnPayClickListener(v -> navController.navigate(Uri.parse("mavbank://utilities/vnpay")));
    }

    @Override
    protected void onStart() {
        super.onStart();
        appLock.onStart();
    }

    @Override
    protected void onStop() {
        super.onStop();
        appLock.onStop(isChangingConfigurations());
    }

    private void onDestinationChanged(@NonNull NavDestination destination) {
        // Customer (hoặc phiên đã mất) không được ở lại khu vực cán bộ: đưa về Home khách hoặc Login
        if (isInOfficerGraph(destination) && !RoleGuard.canAccessOfficer(ServiceLocator.authRepository().getCurrentUser())) {
            redirectFromOfficerArea();
            return;
        }
        boolean showNav = isTabRoot(destination.getId());
        binding.bottomNav.setVisibility(showNav ? android.view.View.VISIBLE : android.view.View.GONE);
        BottomNavView.Tab tab = tabOf(destination);
        if (tab != null) {
            binding.bottomNav.setActiveTab(tab);
        }
        backToHome.setEnabled(showNav && tab != null && tab != BottomNavView.Tab.HOME);
    }

    private static boolean isInOfficerGraph(@NonNull NavDestination destination) {
        for (NavDestination node = destination; node != null; node = node.getParent()) {
            if (node.getId() == R.id.officer_graph) {
                return true;
            }
        }
        return false;
    }

    private void redirectFromOfficerArea() {
        boolean signedIn = ServiceLocator.authRepository().getCurrentUser() != null;
        NavOptions options = new NavOptions.Builder().setPopUpTo(R.id.officer_graph, true).build();
        navController.navigate(signedIn ? R.id.tab_home : R.id.loginFragment, null, options);
    }

    /** Chỉ 4 màn gốc của tab mới hiện thanh nav (khớp Figma: màn chi tiết, thông báo không có nav). */
    private static boolean isTabRoot(int destinationId) {
        return destinationId == R.id.homeFragment || destinationId == R.id.accountListFragment
                || destinationId == R.id.utilitiesFragment || destinationId == R.id.profileFragment;
    }

    @Nullable
    private static BottomNavView.Tab tabOf(@NonNull NavDestination destination) {
        for (NavDestination node = destination; node != null; node = node.getParent()) {
            int id = node.getId();
            if (id == R.id.tab_home) {
                return BottomNavView.Tab.HOME;
            } else if (id == R.id.tab_accounts) {
                return BottomNavView.Tab.ACCOUNTS;
            } else if (id == R.id.utilities_graph) {
                return BottomNavView.Tab.UTILITIES;
            } else if (id == R.id.tab_profile) {
                return BottomNavView.Tab.PROFILE;
            }
        }
        return null;
    }

    private static int graphIdOf(@NonNull BottomNavView.Tab tab) {
        switch (tab) {
            case ACCOUNTS:
                return R.id.tab_accounts;
            case UTILITIES:
                return R.id.utilities_graph;
            case PROFILE:
                return R.id.tab_profile;
            default:
                return R.id.tab_home;
        }
    }

    private void onTabSelected(@NonNull BottomNavView.Tab tab) {
        NavDestination current = navController.getCurrentDestination();
        BottomNavView.Tab currentTab = current == null ? null : tabOf(current);
        if (currentTab == tab) {
            return;
        }
        // Chỉ giữ một tab trong back stack: lưu trạng thái tab đang rời (pop cả graph của nó) và khôi phục tab sắp tới.
        // Không pop về tab_home vì khi đang ở tab khác thì Trang chủ không còn trong stack.
        NavOptions.Builder options = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setRestoreState(true);
        if (currentTab != null) {
            options.setPopUpTo(graphIdOf(currentTab), true, true);
        }
        navController.navigate(graphIdOf(tab), null, options.build());
    }
}
