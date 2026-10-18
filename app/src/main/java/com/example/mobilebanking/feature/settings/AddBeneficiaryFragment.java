package com.example.mobilebanking.feature.settings;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentAddBeneficiaryBinding;
import com.example.mobilebanking.domain.model.Bank;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Thêm người nhận (Figma: Thêm người nhận): chọn ngân hàng, nhập số tài khoản, hệ thống tự tra cứu tên chủ tài khoản
 * (thẻ xanh), tên gợi nhớ không bắt buộc, rồi "Lưu vào danh bạ". Không trùng ngân hàng và số tài khoản.
 */
public class AddBeneficiaryFragment extends Fragment {

    private static final long LOOKUP_DEBOUNCE_MS = 350;

    private FragmentAddBeneficiaryBinding binding;
    private AddBeneficiaryViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pending;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAddBeneficiaryBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(AddBeneficiaryViewModel.class);
        binding.btnSave.setEnabled(false);

        viewModel.getBanks().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                viewModel.ensureDefaultBank(resource.data);
            }
        });
        viewModel.getBank().observe(getViewLifecycleOwner(), bank -> binding.tvBank.setText(bank == null ? ""
                : bank.getName()));
        binding.cardBank.setOnClickListener(v -> pickBank());
        binding.etAccount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                binding.tilAccount.setError(null);
                String digits = s.toString().replaceAll("\\D", "");
                if (pending != null) {
                    handler.removeCallbacks(pending);
                }
                pending = () -> viewModel.setAccount(digits);
                handler.postDelayed(pending, LOOKUP_DEBOUNCE_MS);
            }
        });
        viewModel.getLookup().observe(getViewLifecycleOwner(), this::renderLookup);
        binding.btnSave.setOnClickListener(v -> save());
        binding.tilAccount.setHelperText(getString(R.string.add_account_hint));
    }

    private void pickBank() {
        com.example.mobilebanking.core.Resource<List<Bank>> resource = viewModel.getBanks().getValue();
        if (resource == null || resource.data == null) {
            return;
        }
        List<Bank> banks = resource.data;
        List<String> labels = new ArrayList<>();
        for (Bank bank : banks) {
            labels.add(bank.getName());
        }
        com.example.mobilebanking.ui.dialog.ListPickerDialog.show(requireContext(), R.string.add_pick_bank, labels,
                index -> viewModel.setBank(banks.get(index)));
    }

    private void renderLookup(@NonNull AddBeneficiaryViewModel.LookupState state) {
        binding.cardOwner.setVisibility(state.status == AddBeneficiaryViewModel.LookupState.Status.FOUND
                ? View.VISIBLE : View.GONE);
        binding.btnSave.setEnabled(state.status == AddBeneficiaryViewModel.LookupState.Status.FOUND);
        switch (state.status) {
            case FOUND:
                binding.tvOwner.setText(state.ownerName);
                binding.tilAccount.setHelperText(getString(R.string.add_account_hint));
                break;
            case LOADING:
                binding.tilAccount.setHelperText(getString(R.string.add_looking));
                break;
            case NOT_FOUND:
                binding.tilAccount.setError(getString(R.string.add_not_found));
                break;
            case INVALID:
                binding.tilAccount.setError(getString(R.string.add_account_invalid));
                break;
            default:
                binding.tilAccount.setHelperText(getString(R.string.add_account_hint));
                break;
        }
    }

    private void save() {
        FormUtils.hideKeyboard(requireActivity());
        binding.btnSave.setEnabled(false);
        String alias = binding.etAlias.getText() == null ? "" : binding.etAlias.getText().toString().trim();
        viewModel.save(alias).observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                Snackbar.make(requireActivity().findViewById(android.R.id.content), R.string.add_saved,
                        Snackbar.LENGTH_SHORT).show();
                NavHostFragment.findNavController(this).popBackStack();
            } else if (resource.status == Resource.Status.ERROR) {
                binding.tilAccount.setError(resource.message);
                binding.btnSave.setEnabled(true);
            }
        });
    }

    @Override
    public void onDestroyView() {
        if (pending != null) {
            handler.removeCallbacks(pending);
        }
        super.onDestroyView();
        binding = null;
    }
}
