package com.example.mobilebanking.domain.service.chatbot;

/** Ý định chatbot nhận diện được. Thứ tự khai báo cũng là thứ tự ưu tiên khi hai ý bằng điểm. */
public enum ChatIntent {
    BALANCE,
    RECENT_TRANSACTIONS,
    TRANSFER,
    PHONE_TOPUP,
    BILL_PAYMENT,
    NEAREST_BRANCH,
    SAVING_RATES,
    LOAN,
    DAILY_LIMIT,
    FLIGHT,
    MOVIE,
    HOTEL,
    SHOPPING,
    GREETING,
    UNKNOWN
}
