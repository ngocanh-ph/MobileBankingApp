package com.example.mobilebanking.ui.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.databinding.ItemFlightBinding;
import com.example.mobilebanking.databinding.ItemHotelBinding;
import com.example.mobilebanking.databinding.ItemProductBinding;
import com.example.mobilebanking.domain.model.CatalogItem;
import com.example.mobilebanking.ui.util.ArtDrawables;

/**
 * Ba adapter danh mục dùng chung một kiểu: danh sách {@link CatalogItem} + chọn một mục (chuyến bay, khách sạn, sản
 * phẩm). Mục hết hàng bị làm mờ và không chọn được.
 */
public final class CatalogAdapters {

    /** Chọn một mục còn hàng. */
    public interface OnItemClickListener {
        void onItemClick(@NonNull CatalogItem item);
    }

    private static final float DISABLED_ALPHA = 0.4f;

    private static final DiffUtil.ItemCallback<CatalogItem> DIFF = new DiffUtil.ItemCallback<CatalogItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull CatalogItem oldItem, @NonNull CatalogItem newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull CatalogItem oldItem, @NonNull CatalogItem newItem) {
            return oldItem.getStock() == newItem.getStock() && oldItem.getUnitPrice() == newItem.getUnitPrice();
        }
    };

    private CatalogAdapters() {
    }

    /** Danh sách chuyến bay (Figma: Vé máy bay). */
    public static final class Flights extends ListAdapter<CatalogItem, Flights.Holder> {

        private final OnItemClickListener listener;

        public Flights(@NonNull OnItemClickListener listener) {
            super(DIFF);
            this.listener = listener;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemFlightBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(getItem(position), listener);
        }

        static final class Holder extends RecyclerView.ViewHolder {
            private final ItemFlightBinding binding;

            Holder(@NonNull ItemFlightBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            void bind(@NonNull CatalogItem item, @NonNull OnItemClickListener listener) {
                Context context = binding.getRoot().getContext();
                boolean available = item.getStock() > 0;
                binding.tvAirline.setText(item.getTitle());
                binding.tvBadge.setText(available ? item.detail(CatalogItem.BADGE) : context.getString(R.string.flight_sold_out));
                binding.tvDepart.setText(item.detail(CatalogItem.DEPART));
                binding.tvArrive.setText(item.detail(CatalogItem.ARRIVE));
                binding.tvMeta.setText(context.getString(R.string.flight_item_meta, item.detail(CatalogItem.DURATION),
                        item.detail(CatalogItem.ROUTE)));
                binding.tvPrice.setText(Money.format(item.getUnitPrice()));
                binding.getRoot().setAlpha(available ? 1f : DISABLED_ALPHA);
                binding.getRoot().setEnabled(available);
                binding.getRoot().setOnClickListener(v -> listener.onItemClick(item));
            }
        }
    }

    /** Danh sách khách sạn (Figma: Khách sạn). */
    public static final class Hotels extends ListAdapter<CatalogItem, Hotels.Holder> {

        private final OnItemClickListener listener;

        public Hotels(@NonNull OnItemClickListener listener) {
            super(DIFF);
            this.listener = listener;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemHotelBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(getItem(position), listener);
        }

        static final class Holder extends RecyclerView.ViewHolder {
            private final ItemHotelBinding binding;

            Holder(@NonNull ItemHotelBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            void bind(@NonNull CatalogItem item, @NonNull OnItemClickListener listener) {
                Context context = binding.getRoot().getContext();
                boolean available = item.getStock() > 0;
                binding.viewArt.setBackgroundResource(ArtDrawables.of(item.getArt()));
                binding.tvName.setText(item.getTitle());
                binding.tvArea.setText(item.getSubtitle());
                binding.tvRating.setText(context.getString(R.string.hotel_rating, item.detail(CatalogItem.RATING),
                        item.detail(CatalogItem.REVIEWS)));
                binding.tvPrice.setText(available ? Money.format(item.getUnitPrice())
                        : context.getString(R.string.hotel_sold_out));
                binding.tvPerNight.setVisibility(available ? android.view.View.VISIBLE : android.view.View.GONE);
                binding.getRoot().setAlpha(available ? 1f : DISABLED_ALPHA);
                binding.getRoot().setEnabled(available);
                binding.getRoot().setOnClickListener(v -> listener.onItemClick(item));
            }
        }
    }

    /** Lưới sản phẩm (Figma: Mua sắm). */
    public static final class Products extends ListAdapter<CatalogItem, Products.Holder> {

        private final OnItemClickListener listener;

        public Products(@NonNull OnItemClickListener listener) {
            super(DIFF);
            this.listener = listener;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemProductBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(getItem(position), listener);
        }

        static final class Holder extends RecyclerView.ViewHolder {
            private final ItemProductBinding binding;

            Holder(@NonNull ItemProductBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            void bind(@NonNull CatalogItem item, @NonNull OnItemClickListener listener) {
                Context context = binding.getRoot().getContext();
                boolean available = item.getStock() > 0;
                binding.viewArt.setBackgroundResource(ArtDrawables.of(item.getArt()));
                binding.tvName.setText(item.getTitle());
                binding.tvPrice.setText(available ? Money.format(item.getUnitPrice())
                        : context.getString(R.string.shop_sold_out));
                binding.getRoot().setAlpha(available ? 1f : DISABLED_ALPHA);
                binding.getRoot().setEnabled(available);
                binding.getRoot().setOnClickListener(v -> listener.onItemClick(item));
            }
        }
    }
}
