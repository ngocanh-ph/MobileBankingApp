package com.example.mobilebanking.domain.model.service;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Một mục trong danh mục bán (chuyến bay, suất chiếu, khách sạn, sản phẩm). Bất biến. {@code unitPrice} là giá một
 * đơn vị (vé, ghế, đêm, sản phẩm); {@code stock} là số còn lại; {@code art} là chỉ số bảng màu của ảnh minh họa.
 * {@code details} giữ thông tin hiển thị riêng từng loại (giờ bay, rạp, đánh giá, nhóm hàng...).
 */
public final class CatalogItem {

    // Khóa chi tiết dùng chung giữa nhà cung cấp mock và giao diện
    public static final String DATE = "date";
    public static final String DEPART = "depart";
    public static final String ARRIVE = "arrive";
    public static final String DURATION = "duration";
    public static final String ROUTE = "route";
    public static final String FLIGHT_NO = "flightNo";
    public static final String FROM = "from";
    public static final String TO = "to";
    public static final String BADGE = "badge";
    public static final String MOVIE_ID = "movieId";
    public static final String TIME = "time";
    public static final String CINEMA = "cinema";
    public static final String CINEMA_AREA = "cinemaArea";
    public static final String AREA = "area";
    public static final String RATING = "rating";
    public static final String REVIEWS = "reviews";
    public static final String TAGS = "tags";
    public static final String CATEGORY = "category";

    private final String id;
    private final ServiceType serviceType;
    private final String providerId;
    private final String title;
    private final String subtitle;
    private final long unitPrice;
    private final int stock;
    private final int art;
    private final Map<String, String> details;

    public CatalogItem(@NonNull String id, @NonNull ServiceType serviceType, @NonNull String providerId,
                       @NonNull String title, @NonNull String subtitle, long unitPrice, int stock, int art,
                       @NonNull Map<String, String> details) {
        this.id = id;
        this.serviceType = serviceType;
        this.providerId = providerId;
        this.title = title;
        this.subtitle = subtitle;
        this.unitPrice = unitPrice;
        this.stock = stock;
        this.art = art;
        this.details = Collections.unmodifiableMap(new LinkedHashMap<>(details));
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public ServiceType getServiceType() {
        return serviceType;
    }

    @NonNull
    public String getProviderId() {
        return providerId;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @NonNull
    public String getSubtitle() {
        return subtitle;
    }

    public long getUnitPrice() {
        return unitPrice;
    }

    public int getStock() {
        return stock;
    }

    /** Chỉ số bảng màu ảnh minh họa (0 đến 8). */
    public int getArt() {
        return art;
    }

    @NonNull
    public Map<String, String> getDetails() {
        return details;
    }

    /** Chi tiết theo khóa, chuỗi rỗng nếu không có. */
    @NonNull
    public String detail(@NonNull String key) {
        String value = details.get(key);
        return value == null ? "" : value;
    }

    @NonNull
    public CatalogItem withStock(int newStock) {
        return new CatalogItem(id, serviceType, providerId, title, subtitle, unitPrice, newStock, art, details);
    }
}
