package com.example.mobilebanking.presentation.banking.withdraw;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;

/**
 * Lớp cơ sở cho các màn Rút tiền: cấp WithdrawViewModel dùng chung (gắn với withdraw_graph nên giữ tài khoản, số tiền,
 * ghi chú giữa các màn) và các lối thoát khỏi luồng.
 */
abstract class WithdrawBaseFragment extends Fragment {

    @NonNull
    protected WithdrawViewModel withdrawViewModel() {
        return new ViewModelProvider(
                NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.withdraw_graph),
                ServiceLocator.viewModelFactory()).get(WithdrawViewModel.class);
    }

    /** Thoát luồng về trang chủ (Home còn nằm dưới withdraw_graph trong back stack hoặc được mở lại). */
    protected void goHome(@NonNull NavController nav) {
        if (!nav.popBackStack(R.id.homeFragment, false)) {
            nav.navigate(R.id.tab_home);
        }
    }
}
