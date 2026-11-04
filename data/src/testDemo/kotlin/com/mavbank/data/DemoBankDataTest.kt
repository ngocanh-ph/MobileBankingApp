package com.mavbank.data

import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.TransactionId
import com.mavbank.domain.banking.MoneyCommand
import com.mavbank.data.officer.DemoOfficerRepository
import com.mavbank.domain.officer.AccountProduct
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoBankDataTest {
    @Test fun officerProductsAndCounterUpdateSharedLedgerOnce() = runBlocking {
        val bank = DemoBankData()
        val officer = DemoOfficerRepository(bank)
        val account = (officer.openAccount(DemoBankData.CUSTOMER, AccountProduct.CHECKING, 0, null) as AppResult.Success).value
        assertEquals(3, bank.observeChecking(DemoBankData.CUSTOMER).first().size)
        val first = officer.counterTransaction(DemoBankData.CUSTOMER, account, 500, true, "counter-key")
        assertTrue(first is AppResult.Success)
        assertEquals(first, officer.counterTransaction(DemoBankData.CUSTOMER, account, 500, true, "counter-key"))
        assertTrue(officer.counterTransaction(DemoBankData.CUSTOMER, account, 700, true, "counter-key") is AppResult.Failure)
        assertEquals(500, bank.observeChecking(DemoBankData.CUSTOMER).first().last().balance.minorUnits)
        assertEquals(3, bank.observeTransactions(DemoBankData.CUSTOMER).first().size)
    }
    @Test fun multipleCheckingAccountsAndSavingsWithdrawalToChosenDestination() = runBlocking {
        val data = DemoBankData()
        val before = data.observeChecking(DemoBankData.CUSTOMER).first()
        assertEquals(2, before.size)
        val command = MoneyCommand.SavingsWithdrawal(TransactionId("withdraw-1"), DemoBankData.CUSTOMER,
            "demo-device", "saving-1", "checking-2", Money(100_000_00))
        assertTrue(data.submit(command) is AppResult.Success)
        assertTrue(data.submit(command) is AppResult.Success)
        val after = data.observeChecking(DemoBankData.CUSTOMER).first()
        assertEquals(before[0].balance, after[0].balance)
        assertEquals(before[1].balance.minorUnits + 100_000_00, after[1].balance.minorUnits)
        assertEquals(50_000_000_00 - 100_000_00, data.observeSavings(DemoBankData.CUSTOMER).first()[0].principal.minorUnits)
        assertEquals(3, data.observeTransactions(DemoBankData.CUSTOMER).first().size)
    }
}
