package com.example.mobilebanking.presentation.identity.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.domain.rules.identity.ValidationError;

/**
 * Lớp cơ sở cho các màn Auth: cấp AuthViewModel dùng chung (gắn với nav_graph để giữ trạng thái
 * giữa Login, NewDevice và SmartOtpSetup) và ánh xạ lỗi kiểm tra sang chuỗi tiếng Việt.
 */
public abstract class AuthFragment extends Fragment {

    @NonNull
    protected AuthViewModel authViewModel() {
        return new ViewModelProvider(
                NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.nav_graph),
                ServiceLocator.viewModelFactory()).get(AuthViewModel.class);
    }

    @Nullable
    protected String loginIdMessage(@Nullable ValidationError error) {
        if (error == null) {
            return null;
        }
        return getString(error == ValidationError.EMPTY ? R.string.error_login_id_empty : R.string.error_login_id_invalid);
    }

    @Nullable
    protected String passwordMessage(@Nullable ValidationError error) {
        if (error == null) {
            return null;
        }
        return getString(error == ValidationError.EMPTY ? R.string.error_password_empty : R.string.error_password_short);
    }

    @Nullable
    protected String phoneMessage(@Nullable ValidationError error) {
        if (error == null) {
            return null;
        }
        return getString(error == ValidationError.EMPTY ? R.string.error_phone_empty : R.string.error_phone_invalid);
    }

    @Nullable
    protected String message(@Nullable ValidationError error, @StringRes int incompleteRes) {
        return error == null ? null : getString(incompleteRes);
    }
}
