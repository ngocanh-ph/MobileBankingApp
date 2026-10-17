package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.CatalogItem;
import com.example.mobilebanking.domain.model.ServiceType;

import java.util.List;

/** Danh mục có thể mua (catalog/{itemId}, Security and Data Model B6): chuyến bay, suất chiếu, khách sạn, sản phẩm. */
public interface CatalogRepository {

    /** Các mục của một loại dịch vụ với tồn kho hiện tại; rỗng nếu loại này không có danh mục. */
    @NonNull
    List<CatalogItem> getItems(@NonNull ServiceType type);
}
