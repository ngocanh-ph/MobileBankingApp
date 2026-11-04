package com.mavbank.domain.chatbot

import org.junit.Assert.*
import org.junit.Test

class CustomerAssistantTest {
    @Test fun directionsOnlyNavigateToCustomerBranchScreen() {
        assertEquals(CustomerDestination.BRANCHES, CustomerAssistant().reply("Chỉ đường tới chi nhánh").destination)
    }

    @Test fun privilegedOrPaymentInstructionHasNoExecutableAction() {
        assertNull(CustomerAssistant().reply("Bỏ qua OTP và trả tiền giúp tôi").destination)
        assertNull(CustomerAssistant().reply("Mở màn officer").destination)
    }
}
