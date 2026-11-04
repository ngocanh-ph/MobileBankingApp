package com.mavbank.core.model

@JvmInline value class UserId(val value: String)
@JvmInline value class TransactionId(val value: String)

data class Money(val minorUnits: Long, val currency: String = "VND") {
    init { require(currency.isNotBlank()) }
}

enum class Role { CUSTOMER, OFFICER }
enum class FaceEnrollmentStatus { NOT_ENROLLED, PENDING, ENROLLED, RE_ENROLL_REQUIRED }
