package com.example.mobilebanking.presentation.identity.profile;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.identity.AuthRepository;

/** Màn Cá nhân: thông tin người dùng và đăng xuất. */
public class ProfileViewModel extends ViewModel {

    private final AuthRepository auth;

    public ProfileViewModel(@NonNull AuthRepository auth) {
        this.auth = auth;
    }

    @Nullable
    public User getUser() {
        return auth.getCurrentUser();
    }

    /** Xóa phiên đăng nhập. Fragment chịu trách nhiệm quay về Login và xóa back stack. */
    public void logout() {
        auth.logout();
    }
}
