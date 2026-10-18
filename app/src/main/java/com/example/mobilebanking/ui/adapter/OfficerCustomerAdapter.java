package com.example.mobilebanking.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.databinding.ItemOfficerCustomerBinding;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.CustomerStatus;
import com.example.mobilebanking.feature.officer.OfficerViewModel.RecentCustomer;

/** Danh sách "Khách hàng gần đây" ở Tổng quan cán bộ: avatar chữ cái, tên, CIF và trạng thái, giờ tạo hồ sơ. */
public class OfficerCustomerAdapter extends ListAdapter<RecentCustomer, OfficerCustomerAdapter.ViewHolder> {

    private static final DiffUtil.ItemCallback<RecentCustomer> DIFF = new DiffUtil.ItemCallback<RecentCustomer>() {
        @Override
        public boolean areItemsTheSame(@NonNull RecentCustomer oldItem, @NonNull RecentCustomer newItem) {
            return oldItem.customer.getUid().equals(newItem.customer.getUid());
        }

        @Override
        public boolean areContentsTheSame(@NonNull RecentCustomer oldItem, @NonNull RecentCustomer newItem) {
            return oldItem.hasAccount == newItem.hasAccount
                    && oldItem.customer.getStatus().equals(newItem.customer.getStatus())
                    && oldItem.customer.getKycStatus().equals(newItem.customer.getKycStatus());
        }
    };

    private java.util.function.Consumer<RecentCustomer> onClick;

    public OfficerCustomerAdapter() {
        super(DIFF);
    }

    /** Bấm vào một khách hàng (màn Tra cứu); không đặt thì dòng không bấm được. */
    public void setOnItemClickListener(@Nullable java.util.function.Consumer<RecentCustomer> listener) {
        onClick = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemOfficerCustomerBinding.inflate(LayoutInflater.from(parent.getContext()), parent,
                false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RecentCustomer item = getItem(position);
        holder.bind(item);
        holder.itemView.setOnClickListener(onClick == null ? null : v -> onClick.accept(item));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemOfficerCustomerBinding binding;

        ViewHolder(@NonNull ItemOfficerCustomerBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull RecentCustomer item) {
            Customer customer = item.customer;
            binding.tvInitial.setText(customer.getInitial());
            binding.tvName.setText(customer.getFullName());
            int subRes;
            if (customer.getStatus() == CustomerStatus.PENDING_KYC) {
                subRes = R.string.officer_customer_sub_pending;
            } else if (item.hasAccount) {
                subRes = R.string.officer_customer_sub_has_account;
            } else {
                subRes = R.string.officer_customer_sub_verified;
            }
            binding.tvSub.setText(binding.getRoot().getContext().getString(subRes, customer.getCif()));
            binding.tvTime.setText(DateUtils.formatTime(customer.getCreatedAt()));
        }
    }
}
