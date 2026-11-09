package com.example.mobilebanking.presentation.common.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ItemCustomerLookupBinding;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;

import java.util.function.Consumer;

/**
 * Kết quả ở màn Tra cứu khách hàng của cán bộ (Figma: Officer · Tra cứu khách hàng): thẻ có avatar chữ cái, tên,
 * "CIF ... · số điện thoại che giữa", huy hiệu trạng thái và mũi tên. Bấm một khách để mở màn Sửa thông tin khách.
 */
public class CustomerLookupAdapter extends ListAdapter<Customer, CustomerLookupAdapter.ViewHolder> {

    private static final DiffUtil.ItemCallback<Customer> DIFF = new DiffUtil.ItemCallback<Customer>() {
        @Override
        public boolean areItemsTheSame(@NonNull Customer oldItem, @NonNull Customer newItem) {
            return oldItem.getUid().equals(newItem.getUid());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Customer oldItem, @NonNull Customer newItem) {
            return oldItem.getPhone().equals(newItem.getPhone())
                    && oldItem.getFullName().equals(newItem.getFullName())
                    && oldItem.getStatus().equals(newItem.getStatus());
        }
    };

    private Consumer<Customer> onClick;

    public CustomerLookupAdapter() {
        super(DIFF);
    }

    public void setOnItemClickListener(@Nullable Consumer<Customer> listener) {
        onClick = listener;
    }

    /** "0912345678" thành "0912 ••• 678": chỉ lộ 4 số đầu và 3 số cuối. */
    @NonNull
    public static String maskPhone(@NonNull String phone) {
        if (phone.length() < 8) {
            return phone;
        }
        return phone.substring(0, 4) + " ••• " + phone.substring(phone.length() - 3);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemCustomerLookupBinding.inflate(LayoutInflater.from(parent.getContext()), parent,
                false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Customer customer = getItem(position);
        holder.bind(customer);
        holder.itemView.setOnClickListener(onClick == null ? null : v -> onClick.accept(customer));
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemCustomerLookupBinding binding;

        ViewHolder(@NonNull ItemCustomerLookupBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Customer customer) {
            Context context = binding.getRoot().getContext();
            binding.tvInitial.setText(customer.getInitial());
            binding.tvName.setText(customer.getFullName());
            binding.tvSub.setText(context.getString(R.string.lookup_sub, customer.getCif(),
                    maskPhone(customer.getPhone())));
            CustomerStatus status = customer.getStatus();
            boolean active = status == CustomerStatus.ACTIVE;
            boolean locked = status == CustomerStatus.LOCKED;
            binding.tvStatus.setText(locked ? R.string.lookup_status_locked
                    : active ? R.string.lookup_status_active : R.string.lookup_status_pending);
            binding.tvStatus.setBackgroundResource(locked ? R.drawable.bg_pill_danger
                    : active ? R.drawable.bg_pill_success : R.drawable.bg_pill_warning);
            binding.tvStatus.setTextColor(ContextCompat.getColor(context, locked ? R.color.mav_text_negative
                    : active ? R.color.mav_text_positive : R.color.mav_state_warning));
        }
    }
}
