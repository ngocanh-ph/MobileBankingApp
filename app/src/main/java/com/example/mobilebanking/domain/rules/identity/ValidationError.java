package com.example.mobilebanking.domain.rules.identity;

/** Lý do dữ liệu nhập không hợp lệ. Lớp UI ánh xạ sang chuỗi tiếng Việt để hiển thị. */
public enum ValidationError {
    EMPTY,
    INVALID_FORMAT,
    TOO_SHORT,
    INCOMPLETE,
    /** Định dạng đúng nhưng giá trị ngoài khoảng cho phép (ví dụ ngày sinh ở tương lai, chưa đủ 18 tuổi). */
    OUT_OF_RANGE
}
