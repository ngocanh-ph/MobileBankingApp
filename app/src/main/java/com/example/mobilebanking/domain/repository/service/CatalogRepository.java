package com.example.mobilebanking.domain.repository.service;

import com.example.mobilebanking.domain.model.service.CatalogItem;
import com.example.mobilebanking.domain.model.service.ServiceType;
import androidx.annotation.NonNull;

import java.util.List;
import java.util.Set;

/** Danh mục có thể mua (catalog/{itemId}, Security and Data Model B6): chuyến bay, suất chiếu, khách sạn, sản phẩm. */
public interface CatalogRepository {

    /** Các mục của một loại dịch vụ với tồn kho hiện tại; rỗng nếu loại này không có danh mục. */
    @NonNull
    List<CatalogItem> getItems(@NonNull ServiceType type);

    /** Ghế đã bán hoặc đã giữ của một suất chiếu (nhãn như "E5"); rỗng nếu mục không phải suất chiếu. */
    @NonNull
    Set<String> getTakenSeats(@NonNull String itemId);
}
