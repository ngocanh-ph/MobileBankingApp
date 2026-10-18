package com.example.mobilebanking.feature.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentBeneficiaryListBinding;
import com.example.mobilebanking.databinding.ItemBeneficiaryManageBinding;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.function.Consumer;

/** Danh bạ người nhận: xem, xóa (sau khi xác nhận) và thêm người nhận mới. Đây chính là danh bạ ở "Chọn người nhận". */
public class BeneficiaryListFragment extends Fragment {

    private FragmentBeneficiaryListBinding binding;
    private BeneficiaryViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBeneficiaryListBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(BeneficiaryViewModel.class);
        Adapter adapter = new Adapter(this::confirmRemove);
        binding.rvBeneficiaries.setAdapter(adapter);
        binding.btnAdd.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_beneficiaries_to_add));
        viewModel.getBeneficiaries().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status != Resource.Status.SUCCESS || resource.data == null) {
                return;
            }
            adapter.submitList(resource.data);
            binding.tvEmpty.setVisibility(resource.data.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void confirmRemove(@NonNull Beneficiary beneficiary) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.ben_remove_title)
                .setMessage(getString(R.string.ben_remove_body, beneficiary.getLabel()))
                .setNegativeButton(R.string.pin_cancel, null)
                .setPositiveButton(R.string.ben_remove_ok, (d, w) ->
                        viewModel.remove(beneficiary.getId()).observe(getViewLifecycleOwner(), resource -> {
                            if (resource.status == Resource.Status.SUCCESS) {
                                Snackbar.make(binding.getRoot(), R.string.ben_removed, Snackbar.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static final class Adapter extends ListAdapter<Beneficiary, Adapter.Holder> {

        private final Consumer<Beneficiary> onRemove;

        Adapter(Consumer<Beneficiary> onRemove) {
            super(new DiffUtil.ItemCallback<Beneficiary>() {
                @Override
                public boolean areItemsTheSame(@NonNull Beneficiary a, @NonNull Beneficiary b) {
                    return a.getId().equals(b.getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Beneficiary a, @NonNull Beneficiary b) {
                    return a.getLabel().equals(b.getLabel()) && a.getAlias().equals(b.getAlias());
                }
            });
            this.onRemove = onRemove;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemBeneficiaryManageBinding.inflate(LayoutInflater.from(parent.getContext()), parent,
                    false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Beneficiary item = getItem(position);
            holder.binding.tvInitial.setText(item.getInitial());
            holder.binding.tvName.setText(item.getLabel());
            String sub = item.getAlias().isEmpty() ? item.getBankCode() + " · " + item.getAccountNumber()
                    : item.getName() + " · " + item.getBankCode() + " " + item.getAccountNumber();
            holder.binding.tvSub.setText(sub);
            holder.binding.btnRemove.setContentDescription(holder.binding.getRoot().getContext()
                    .getString(R.string.ben_cd_remove, item.getLabel()));
            holder.binding.btnRemove.setOnClickListener(v -> onRemove.accept(item));
        }

        static final class Holder extends RecyclerView.ViewHolder {
            final ItemBeneficiaryManageBinding binding;

            Holder(@NonNull ItemBeneficiaryManageBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
