package com.example.mobilebanking.feature.profile;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;

/**
 * Thông tin cá nhân của khách đang đăng nhập để hiển thị. Họ tên, CCCD, ngày sinh, số điện thoại chỉ cán bộ sửa; khách tự
 * sửa email và địa chỉ qua profile_edit_graph ({@link SelfEditViewModel}).
 */
public class PersonalInfoViewModel extends ViewModel {

    private final User user;
    private final Customer customer;

    public PersonalInfoViewModel(@NonNull AuthRepository auth, @NonNull CustomerRepository customers) {
        this.user = auth.getCurrentUser();
        this.customer = user == null ? null : customers.findByUid(user.getId());
    }

    @Nullable
    public User getUser() {
        return user;
    }

    /** Hồ sơ khách; null với cán bộ hoặc khi mất phiên. */
    @Nullable
    public Customer getCustomer() {
        return customer;
    }
}
