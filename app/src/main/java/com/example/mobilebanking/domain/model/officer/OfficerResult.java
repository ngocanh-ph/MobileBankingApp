package com.example.mobilebanking.domain.model.officer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Kết quả một thao tác của cán bộ: thành công kèm giá trị, hoặc bị từ chối kèm {@link OfficerError}. */
public final class OfficerResult<T> {

    private final T value;
    private final OfficerError error;

    private OfficerResult(@Nullable T value, @Nullable OfficerError error) {
        this.value = value;
        this.error = error;
    }

    @NonNull
    public static <T> OfficerResult<T> ok(@NonNull T value) {
        return new OfficerResult<>(value, null);
    }

    @NonNull
    public static <T> OfficerResult<T> fail(@NonNull OfficerError error) {
        return new OfficerResult<>(null, error);
    }

    public boolean isSuccess() {
        return error == null;
    }

    /** Giá trị khi thành công, null khi thất bại. */
    @Nullable
    public T getValue() {
        return value;
    }

    /** Lỗi khi thất bại, null khi thành công. */
    @Nullable
    public OfficerError getError() {
        return error;
    }
}
