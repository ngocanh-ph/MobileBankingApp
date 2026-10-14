package com.example.mobilebanking.domain.rules;

/** Lý do dữ liệu nhập không hợp lệ. Lớp UI ánh xạ sang chuỗi tiếng Việt để hiển thị. */
public enum ValidationError {
    EMPTY,
    INVALID_FORMAT,
    TOO_SHORT,
    INCOMPLETE
}
