package com.example.mobilebanking.presentation.common.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Gói giá trị chỉ được xử lý một lần (điều hướng, hiện thông báo) để không bị phát lại khi
 * Fragment được tạo lại (xoay màn hình, quay về từ màn khác).
 */
public final class Event<T> {

    private final T content;
    private boolean handled = false;

    public Event(@NonNull T content) {
        this.content = content;
    }

    /** Trả về nội dung nếu chưa ai xử lý, ngược lại trả null. */
    @Nullable
    public T getContentIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    @NonNull
    public T peekContent() {
        return content;
    }
}
