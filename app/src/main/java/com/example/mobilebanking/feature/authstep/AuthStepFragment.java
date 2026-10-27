package com.example.mobilebanking.feature.authstep;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.feature.account.ProductActionViewModel;
import com.example.mobilebanking.feature.profile.SelfEditViewModel;
import com.example.mobilebanking.feature.settings.SettingsActionViewModel;
import com.example.mobilebanking.feature.transfer.TransferViewModel;
import com.example.mobilebanking.feature.withdraw.WithdrawViewModel;
import com.example.mobilebanking.feature.utilities.UtilitiesViewModel;

/**
 * Lớp cơ sở cho các màn xác thực dùng chung: tìm {@link AuthStepHost} theo graph chứa màn hiện tại. Cùng một lớp
 * Fragment được đặt trong transfer_graph và utilities_graph; mỗi graph có ViewModel riêng cài đặt {@link AuthStepHost}.
 */
public abstract class AuthStepFragment extends Fragment {

    @NonNull
    protected AuthStepHost authHost() {
        NavController nav = NavHostFragment.findNavController(this);
        NavDestination destination = nav.getCurrentDestination();
        int graphId = destination == null || destination.getParent() == null ? 0 : destination.getParent().getId();
        ViewModelProvider.Factory factory = ServiceLocator.viewModelFactory();
        if (graphId == R.id.utilities_graph) {
            return new ViewModelProvider(nav.getViewModelStoreOwner(R.id.utilities_graph), factory)
                    .get(UtilitiesViewModel.class);
        }
        if (graphId == R.id.withdraw_graph) {
            return new ViewModelProvider(nav.getViewModelStoreOwner(graphId), factory).get(WithdrawViewModel.class);
        }
        if (graphId == R.id.profile_edit_graph) {
            return new ViewModelProvider(nav.getViewModelStoreOwner(graphId), factory).get(SelfEditViewModel.class);
        }
        if (graphId == R.id.settings_graph) {
            return new ViewModelProvider(nav.getViewModelStoreOwner(graphId), factory).get(SettingsActionViewModel.class);
        }
        if (graphId == R.id.saving_graph || graphId == R.id.loan_graph) {
            return new ViewModelProvider(nav.getViewModelStoreOwner(graphId), factory)
                    .get(ProductActionViewModel.class);
        }
        return new ViewModelProvider(nav.getViewModelStoreOwner(R.id.transfer_graph), factory)
                .get(TransferViewModel.class);
    }
}
