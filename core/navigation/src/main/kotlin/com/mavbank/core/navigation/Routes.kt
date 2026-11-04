package com.mavbank.core.navigation

import com.mavbank.core.model.Role

enum class RootRoute(val path: String, val requiredRole: Role? = null) {
    ENTRY("entry"), CUSTOMER("customer", Role.CUSTOMER), OFFICER("officer", Role.OFFICER),
    NEW_DEVICE("new-device", Role.CUSTOMER), SECURITY("security", Role.CUSTOMER),
    SMART_OTP_SETUP("smart-otp-setup", Role.CUSTOMER), FACE_STATUS("face-status", Role.CUSTOMER),
    FACE_PENDING("face-pending", Role.CUSTOMER), FACE_ENROLL("face-enroll", Role.CUSTOMER),
    OFFICER_BIOMETRICS("officer-biometrics", Role.OFFICER),
    OFFICER_PROFILE("officer-profile", Role.OFFICER),
    OFFICER_ONBOARDING("officer-onboarding", Role.OFFICER),
    OFFICER_CUSTOMERS("officer-customers", Role.OFFICER),
    OFFICER_ACCOUNT_OPENING("officer-account-opening", Role.OFFICER),
    OFFICER_MORTGAGES("officer-mortgages", Role.OFFICER),
    OFFICER_INTEREST_RATES("officer-interest-rates", Role.OFFICER),
    OFFICER_COUNTER("officer-counter", Role.OFFICER)
}

sealed interface NavigationCommand {
    data class GoTo(val route: RootRoute) : NavigationCommand
    data object Back : NavigationCommand
}

fun canOpen(route: RootRoute, role: Role?): Boolean = route.requiredRole == null || route.requiredRole == role
