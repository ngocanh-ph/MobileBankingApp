package com.example.mobilebanking.domain.model.account;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;

/** Gốc dùng để tính lãi phải là số dư thật, kể cả sổ do cán bộ mở (gốc ban đầu ghi 0, tiền vào sau bằng giao dịch nạp). */
public class AccountSavingPrincipalTest {

    private static final LocalDate START = LocalDate.of(2026, 11, 5);

    private static Account officerOpened(long balance) {
        // Sổ cán bộ mở: SavingTerms.originalPrincipal = 0 (dữ liệu cũ), nhưng số dư đã có tiền
        Account empty = Account.saving("9014499994", "cus-1", "Tiết kiệm 1 tháng", 0, 3.6, 1, START.plusMonths(1),
                new SavingTerms(START, null, 0, false));
        return empty.afterCredit(balance);
    }

    @Test
    public void unsettledSaving_usesLiveBalanceNotStoredOriginal() {
        assertEquals(1_000_000L, officerOpened(1_000_000L).getSavingPrincipal());
    }

    @Test
    public void partialWithdrawal_reducesPrincipalUsedForInterest() {
        Account afterPartial = officerOpened(1_000_000L).afterWithdrawal(400_000L);
        assertEquals(600_000L, afterPartial.getSavingPrincipal());
    }

    @Test
    public void settledSaving_readsStoredOriginalBecauseBalanceIsZero() {
        Account settled = Account.saving("9014499994", "cus-1", "Tiết kiệm", 5_000_000L, 3.6, 1, START.plusMonths(1))
                .asSettledSaving();
        assertEquals(0L, settled.getBalance());
        assertEquals(5_000_000L, settled.getSavingPrincipal());
    }

    @Test
    public void savingWithoutTerms_fallsBackToBalance() {
        Account noTerms = Account.saving("9014499994", "cus-1", "Tiết kiệm", 2_000_000L, 3.6, 1, START.plusMonths(1));
        assertEquals(2_000_000L, noTerms.getSavingPrincipal());
    }
}
