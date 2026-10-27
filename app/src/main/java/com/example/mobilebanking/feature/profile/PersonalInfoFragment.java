package com.example.mobilebanking.feature.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentPersonalInfoBinding;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.ui.components.InfoRowView;
import com.google.android.material.snackbar.Snackbar;

/**
 * Thông tin cá nhân (Figma: Thông tin cá nhân): họ tên, CCCD che giữa, ngày sinh, điện thoại, email, địa chỉ. Khách chỉ
 * tự sửa được email và địa chỉ (nút Chỉnh sửa, sang profile_edit_graph); các trường còn lại do cán bộ cập nhật ở quầy.
 */
public class PersonalInfoFragment extends Fragment {

    private FragmentPersonalInfoBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPersonalInfoBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        PersonalInfoViewModel viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory())
                .get(PersonalInfoViewModel.class);
        User user = viewModel.getUser();
        if (user == null) {
            view.post(() -> androidx.navigation.fragment.NavHostFragment.findNavController(this)
                    .navigate(R.id.action_global_logout));
            return;
        }
        binding.tvAvatar.setText(user.getInitial());
        binding.tvName.setText(user.getDisplayName());
        Customer customer = viewModel.getCustomer();
        if (customer == null) {
            binding.tvRole.setText(user.getRole() == Role.OFFICER ? R.string.role_officer : R.string.role_customer);
            binding.cardInfo.setVisibility(View.GONE);
            binding.btnEdit.setVisibility(View.GONE);
            return;
        }
        binding.tvRole.setText(getString(R.string.pi_role_customer, customer.getCif()));
        row(binding.rowCccd, R.string.pi_cccd, maskNationalId(customer.getNationalId()));
        row(binding.rowDob, R.string.pi_dob, DateUtils.formatDate(customer.getDateOfBirth()));
        row(binding.rowPhone, R.string.pi_phone, formatPhone(customer.getPhone()));
        row(binding.rowEmail, R.string.pi_email, orEmpty(customer.getEmail()));
        row(binding.rowAddress, R.string.pi_address, orEmpty(customer.getAddress()));
        binding.btnEdit.setOnClickListener(v -> androidx.navigation.fragment.NavHostFragment.findNavController(this)
                .navigate(R.id.profile_edit_graph));
        if (getArguments() != null && getArguments().getBoolean("edited", false)) {
            Snackbar.make(binding.getRoot(), R.string.pi_edit_done, Snackbar.LENGTH_LONG).show();
        }
    }

    private void row(@NonNull InfoRowView row, int label, @NonNull String value) {
        row.setLabel(getString(label));
        row.setValue(value);
    }

    @NonNull
    private String orEmpty(@NonNull String value) {
        return value.isEmpty() ? getString(R.string.pi_empty) : value;
    }

    /** "079201001234" thành "079 201 ••• 234": chỉ lộ 6 số đầu và 3 số cuối. */
    @NonNull
    static String maskNationalId(@NonNull String id) {
        if (id.length() < 9) {
            return id;
        }
        return id.substring(0, 3) + " " + id.substring(3, 6) + " ••• " + id.substring(id.length() - 3);
    }

    /** "0901234567" thành "0901 234 567". */
    @NonNull
    static String formatPhone(@NonNull String phone) {
        if (phone.length() != 10) {
            return phone;
        }
        return phone.substring(0, 4) + " " + phone.substring(4, 7) + " " + phone.substring(7);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
