package com.mavbank.domain.banking

import com.mavbank.core.model.Money
import com.mavbank.core.model.UserId

/** Validates the product-specific withdrawal before the shared authentication flow starts. */
object SavingsWithdrawalRules {
    fun amount(text: String, available: Money): Money? {
        if (!text.matches(Regex("[0-9]{1,15}"))) return null
        val units = text.toLongOrNull() ?: return null
        if (units <= 0 || units > available.minorUnits / 100) return null
        return Money(units * 100, available.currency)
    }

    fun valid(source: SavingsAccount, destination: CheckingAccount, actor: UserId, amount: Money): Boolean =
        source.ownerId == actor && destination.ownerId == actor && source.status == "ACTIVE" &&
            amount.currency == source.principal.currency && amount.minorUnits > 0 &&
            amount.minorUnits <= source.principal.minorUnits
}
