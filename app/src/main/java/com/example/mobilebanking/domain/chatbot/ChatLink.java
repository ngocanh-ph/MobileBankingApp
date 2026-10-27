package com.example.mobilebanking.domain.chatbot;

/** Màn hình trong app mà câu trả lời của chatbot có thể dẫn tới (deep link nội bộ). */
public enum ChatLink {
    ACCOUNTS,
    TRANSFER,
    PHONE_TOPUP,
    BILL_PAYMENT,
    BRANCH_MAP,
    /** Lịch sử giao dịch (không lọc). */
    HISTORY,
    /** Lịch sử giao dịch đã lọc theo tháng hiện tại. */
    HISTORY_THIS_MONTH,
    /** Chi tiết một sổ tiết kiệm; số tài khoản nằm ở {@link ChatReply#getLinkArg()}. */
    SAVING_DETAIL,
    /** Chi tiết một khoản vay; số tài khoản nằm ở {@link ChatReply#getLinkArg()}. */
    LOAN_DETAIL,
    /** Màn đổi hạn mức giao dịch. */
    LIMITS
}
