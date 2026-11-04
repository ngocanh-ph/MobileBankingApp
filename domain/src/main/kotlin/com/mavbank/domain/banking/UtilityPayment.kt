package com.mavbank.domain.banking

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId

enum class UtilityCategory(val title: String, val referenceLabel: String) {
    ELECTRICITY("Tiền điện", "Mã khách hàng"), WATER("Tiền nước", "Mã khách hàng"),
    MOBILE_TOPUP("Nạp điện thoại", "Số điện thoại"), FLIGHT("Vé máy bay", "Mã đặt chỗ"),
    MOVIE("Vé xem phim", "Mã đặt vé"), HOTEL("Khách sạn", "Mã đặt phòng"),
    ORDER("Đơn hàng", "Mã đơn hàng")
}

/** The selected product or bill must already have a payable quote from a trusted provider. */
data class UtilityQuote(val category: UtilityCategory, val reference: String, val amount: Money)

interface UtilityCatalog {
    suspend fun quote(customerId: UserId, category: UtilityCategory, reference: String): AppResult<UtilityQuote>
}

class PrepareUtilityPayment(private val catalog: UtilityCatalog) {
    suspend fun prepare(customerId: UserId, category: UtilityCategory, reference: String): AppResult<UtilityQuote> {
        val normalized = reference.trim()
        if (normalized.isEmpty() || normalized.length > 160) return AppResult.Failure(AppError.Unknown("Mã thanh toán không hợp lệ"))
        return catalog.quote(customerId, category, normalized)
    }
}

class SubmitUtilityPayment(private val gateway: MoneyCommandGateway) {
    suspend fun submit(command: MoneyCommand.UtilityPayment): AppResult<TransactionId> {
        if (command.reference.isBlank() || command.sourceCheckingId.isBlank() ||
            command.amount.currency != "VND" || command.amount.minorUnits <= 0)
            return AppResult.Failure(AppError.Unknown("Thông tin thanh toán không hợp lệ"))
        return gateway.submit(command)
    }
}
