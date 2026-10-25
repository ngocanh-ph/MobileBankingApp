package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;

/** Lỗi truy cập Firebase (mạng, quyền, hết thời gian) được gói lại để lớp gọi bắt chung một kiểu. */
public final class FirebaseDataException extends RuntimeException {

    public FirebaseDataException(@NonNull Throwable cause) {
        super(cause.getMessage(), cause);
    }
}
