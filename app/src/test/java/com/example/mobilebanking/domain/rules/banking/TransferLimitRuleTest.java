package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.rules.identity.ValidationResult;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountStatus;
import com.example.mobilebanking.domain.model.banking.Policy;

import org.junit.Test;

import java.time.LocalDate;

public class TransferLimitRuleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 14);
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);

    private final TransferLimitRule rule = new TransferLimitRule(Policy.simulatedDefault());

    private static Account account(long balance, long perTxn, long daily, long used, LocalDate usedDate,
                                   AccountStatus status) {
        return Account.checking("3344345334", "uid", "Thanh toán chính", balance, status, perTxn, daily, used,
                usedDate);
    }

    private static Account account(long balance) {
        return account(balance, 500_000_000L, 1_000_000_000L, 0, null, AccountStatus.ACTIVE);
    }

    private static void assertCode(ValidationResult.Code expected, ValidationResult actual) {
        assertEquals(expected, actual.getCode());
        assertEquals(expected == ValidationResult.Code.OK, actual.isValid());
    }

    // ---- hợp lệ ----

    @Test
    public void validTransfer_isOk() {
        ValidationResult result = rule.validate(account(5_000_000L), 1_000_000L, 0, false, TODAY);
        assertCode(ValidationResult.Code.OK, result);
        assertEquals(0L, result.getLimit());
    }

    // ---- trạng thái tài khoản ----

    @Test
    public void frozenAndClosedAccounts_areRejected() {
        assertCode(ValidationResult.Code.ACCOUNT_NOT_ACTIVE, rule.validate(
                account(5_000_000L, 500_000_000L, 1_000_000_000L, 0, null, AccountStatus.FROZEN),
                1_000L, 0, false, TODAY));
        assertCode(ValidationResult.Code.ACCOUNT_NOT_ACTIVE, rule.validate(
                account(5_000_000L, 500_000_000L, 1_000_000_000L, 0, null, AccountStatus.CLOSED),
                1_000L, 0, false, TODAY));
    }

    @Test
    public void inactiveAccount_isReportedBeforeAnyOtherError() {
        Account frozen = account(0L, 500_000_000L, 1_000_000_000L, 0, null, AccountStatus.FROZEN);
        assertCode(ValidationResult.Code.ACCOUNT_NOT_ACTIVE, rule.validate(frozen, 0L, 0, false, TODAY));
    }

    // ---- số tiền ----

    @Test
    public void zeroAndNegativeAmounts_areRejected() {
        assertCode(ValidationResult.Code.AMOUNT_NOT_POSITIVE, rule.validate(account(1_000L), 0L, 0, false, TODAY));
        assertCode(ValidationResult.Code.AMOUNT_NOT_POSITIVE, rule.validate(account(1_000L), -5L, 0, false, TODAY));
    }

    // ---- số dư ----

    @Test
    public void balance_exactlyAmountPlusFeeIsOk() {
        assertCode(ValidationResult.Code.OK, rule.validate(account(101_100L), 100_000L, 1_100L, true, TODAY));
    }

    @Test
    public void balance_oneShortOfAmountPlusFeeIsRejected() {
        ValidationResult result = rule.validate(account(101_099L), 100_000L, 1_100L, true, TODAY);
        assertCode(ValidationResult.Code.INSUFFICIENT_BALANCE, result);
        assertEquals(101_099L, result.getLimit());
    }

    @Test
    public void balance_feeCountsEvenWhenAmountAloneFits() {
        // đủ tiền cho số tiền chuyển nhưng không đủ trả thêm phí
        assertCode(ValidationResult.Code.INSUFFICIENT_BALANCE,
                rule.validate(account(100_000L), 100_000L, 1_100L, true, TODAY));
    }

    // ---- hạn mức mỗi giao dịch ----

    @Test
    public void perTxnLimit_exactlyAtLimitIsOk_oneOverIsRejected() {
        Account a = account(1_000_000_000L, 50_000_000L, 1_000_000_000L, 0, null, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.OK, rule.validate(a, 50_000_000L, 0, false, TODAY));
        ValidationResult over = rule.validate(a, 50_000_001L, 0, false, TODAY);
        assertCode(ValidationResult.Code.EXCEEDS_PER_TXN_LIMIT, over);
        assertEquals(50_000_000L, over.getLimit());
    }

    // ---- hạn mức ngày ----

    @Test
    public void dailyLimit_totalExactlyAtLimitIsOk() {
        Account a = account(1_000_000_000L, 500_000_000L, 100_000_000L, 60_000_000L, TODAY, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.OK, rule.validate(a, 40_000_000L, 0, false, TODAY));
    }

    @Test
    public void dailyLimit_oneOverIsRejectedWithRemaining() {
        Account a = account(1_000_000_000L, 500_000_000L, 100_000_000L, 60_000_000L, TODAY, AccountStatus.ACTIVE);
        ValidationResult result = rule.validate(a, 40_000_001L, 0, false, TODAY);
        assertCode(ValidationResult.Code.EXCEEDS_DAILY_LIMIT, result);
        assertEquals(40_000_000L, result.getLimit());
    }

    @Test
    public void dailyLimit_resetsWhenDailyDateIsNotToday() {
        // hôm qua đã dùng hết hạn mức, hôm nay vẫn chuyển được vì dailyUsed tự về 0
        Account a = account(1_000_000_000L, 500_000_000L, 100_000_000L, 100_000_000L, YESTERDAY, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.OK, rule.validate(a, 100_000_000L, 0, false, TODAY));
    }

    @Test
    public void dailyLimit_nullDailyDateMeansNothingUsed() {
        Account a = account(1_000_000_000L, 500_000_000L, 100_000_000L, 99_000_000L, null, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.OK, rule.validate(a, 100_000_000L, 0, false, TODAY));
    }

    @Test
    public void dailyLimit_usedTodayCountsTowardsLimit() {
        Account a = account(1_000_000_000L, 500_000_000L, 100_000_000L, 100_000_000L, TODAY, AccountStatus.ACTIVE);
        ValidationResult result = rule.validate(a, 1L, 0, false, TODAY);
        assertCode(ValidationResult.Code.EXCEEDS_DAILY_LIMIT, result);
        assertEquals(0L, result.getLimit());
    }

    // ---- liên ngân hàng ----

    @Test
    public void interbank_exactlyFiveHundredMillionIsOk_oneOverIsRejected() {
        Account a = account(2_000_000_000L, 2_000_000_000L, 2_000_000_000L, 0, null, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.OK, rule.validate(a, 500_000_000L, 5_500L, true, TODAY));
        ValidationResult over = rule.validate(a, 500_000_001L, 5_500L, true, TODAY);
        assertCode(ValidationResult.Code.EXCEEDS_INTERBANK_LIMIT, over);
        assertEquals(500_000_000L, over.getLimit());
    }

    @Test
    public void internal_isNotCappedByInterbankMax() {
        Account a = account(2_000_000_000L, 2_000_000_000L, 2_000_000_000L, 0, null, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.OK, rule.validate(a, 600_000_000L, 0, false, TODAY));
    }

    // ---- thứ tự kiểm tra ----

    @Test
    public void balanceIsCheckedBeforeLimits() {
        Account a = account(1_000L, 500L, 500L, 0, null, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.INSUFFICIENT_BALANCE, rule.validate(a, 2_000L, 0, false, TODAY));
    }

    @Test
    public void perTxnIsCheckedBeforeDaily() {
        Account a = account(1_000_000L, 1_000L, 1_000L, 0, null, AccountStatus.ACTIVE);
        assertCode(ValidationResult.Code.EXCEEDS_PER_TXN_LIMIT, rule.validate(a, 2_000L, 0, false, TODAY));
    }

    @Test
    public void errorResultsAreNeverValid() {
        assertFalse(ValidationResult.error(ValidationResult.Code.EXCEEDS_DAILY_LIMIT, 1).isValid());
    }

    @Test(expected = IllegalArgumentException.class)
    public void okIsNotAnError() {
        ValidationResult.error(ValidationResult.Code.OK, 0);
    }

    // ---- tài khoản mock 150 triệu, hạn mức mặc định 500 triệu/giao dịch và 1 tỷ/ngày ----

    @Test
    public void thirdMockAccount_canSendAboveBiometricThreshold() {
        Account a = Account.checking("5588776611", "uid", "Thanh toán dự phòng", 150_000_000L);
        assertEquals(500_000_000L, a.getPerTxnLimit());
        assertEquals(1_000_000_000L, a.getDailyLimit());
        assertCode(ValidationResult.Code.OK, rule.validate(a, 12_000_000L, 5_500L, true, TODAY));
        assertCode(ValidationResult.Code.OK, rule.validate(a, 50_000_000L, 0, false, TODAY));
    }

    @Test
    public void thirdMockAccount_cannotSpendWholeBalanceAsInterbankBecauseOfFee() {
        Account a = Account.checking("5588776611", "uid", "Thanh toán dự phòng", 150_000_000L);
        assertCode(ValidationResult.Code.OK, rule.validate(a, 150_000_000L, 0, false, TODAY));
        assertCode(ValidationResult.Code.INSUFFICIENT_BALANCE, rule.validate(a, 150_000_000L, 5_500L, true, TODAY));
    }

    // ---- Account: hạn mức ngày ----

    @Test
    public void account_effectiveDailyUsedAndRemaining() {
        Account usedToday = account(1L, 1L, 100L, 30L, TODAY, AccountStatus.ACTIVE);
        assertEquals(30L, usedToday.getEffectiveDailyUsed(TODAY));
        assertEquals(70L, usedToday.getDailyRemaining(TODAY));
        assertEquals(0L, usedToday.getEffectiveDailyUsed(TODAY.plusDays(1)));
        assertEquals(100L, usedToday.getDailyRemaining(TODAY.plusDays(1)));
        assertTrue(account(1L, 1L, 100L, 150L, TODAY, AccountStatus.ACTIVE).getDailyRemaining(TODAY) == 0);
    }
}
