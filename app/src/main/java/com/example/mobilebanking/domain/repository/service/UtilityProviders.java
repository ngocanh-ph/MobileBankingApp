package com.example.mobilebanking.domain.repository.service;

import com.example.mobilebanking.domain.model.service.ServiceType;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Arrays;
import java.util.List;

/** Danh sách nhà cung cấp, chọn đúng provider theo loại dịch vụ. */
public final class UtilityProviders {

    private final List<UtilityProvider> providers;

    public UtilityProviders(@NonNull UtilityProvider... providers) {
        this.providers = Arrays.asList(providers);
    }

    @Nullable
    public UtilityProvider forType(@NonNull ServiceType type) {
        for (UtilityProvider provider : providers) {
            if (provider.supports(type)) {
                return provider;
            }
        }
        return null;
    }
}
