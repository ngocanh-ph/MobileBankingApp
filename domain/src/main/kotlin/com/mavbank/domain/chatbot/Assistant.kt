package com.mavbank.domain.chatbot

enum class CustomerDestination { UTILITIES, BRANCHES, ACCOUNTS, HISTORY }
data class AssistantReply(val text: String, val destination: CustomerDestination? = null)

/** Only customer read/navigation intents are represented. No command or privileged route exists. */
class CustomerAssistant {
    fun reply(question: String): AssistantReply {
        val text = question.trim().lowercase()
        if (text.isEmpty()) return AssistantReply("Bạn muốn tìm thông tin gì?")
        return when {
            listOf("chi nhánh", "bản đồ", "chỉ đường").any { it in text } ->
                AssistantReply("Bạn có thể xem chi nhánh và mở chỉ đường đi bộ.", CustomerDestination.BRANCHES)
            listOf("tiện ích", "hóa đơn", "điện thoại", "máy bay", "phim", "khách sạn", "đơn hàng").any { it in text } ->
                AssistantReply("Mở Tiện ích để kiểm tra khoản cần thanh toán và xác thực giao dịch.", CustomerDestination.UTILITIES)
            listOf("tài khoản", "số dư").any { it in text } ->
                AssistantReply("Bạn có thể xem các tài khoản của mình trong mục Tài khoản.", CustomerDestination.ACCOUNTS)
            listOf("lịch sử", "giao dịch").any { it in text } ->
                AssistantReply("Bạn có thể xem giao dịch đã ghi nhận trong Lịch sử.", CustomerDestination.HISTORY)
            else -> AssistantReply("Mình có thể giúp bạn tìm tài khoản, lịch sử, tiện ích hoặc chi nhánh. Giao dịch luôn cần bạn kiểm tra và xác thực trong màn tương ứng.")
        }
    }
}
