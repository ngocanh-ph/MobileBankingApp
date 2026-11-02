package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.InstallmentStatus;
import com.example.mobilebanking.domain.model.banking.LoanTerms;
import com.example.mobilebanking.domain.model.banking.RepaymentFrequency;
import com.example.mobilebanking.domain.model.banking.RepaymentMethod;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

public class LoanSchedulerTest {

    private static final LocalDate START = LocalDate.of(2026, 10, 15);
    private static final long P = 500_000_000L;

    private static LoanTerms terms(long principal, double rate, int years, RepaymentMethod method,
                                   RepaymentFrequency frequency) {
        return new LoanTerms(principal, rate, years, method, frequency, START);
    }

    private static List<Installment> schedule(LoanTerms terms) {
        return LoanSchedulers.generate(terms);
    }

    // ---- Dư nợ giảm dần ----

    @Test
    public void reducing_firstInstallmentMatchesProductDefinitionExample() {
        List<Installment> list = schedule(terms(P, 9, 10, RepaymentMethod.REDUCING_BALANCE, RepaymentFrequency.MONTHLY));
        Installment first = list.get(0);
        assertEquals(4_166_667L, first.getPrincipalPart());
        assertEquals(3_750_000L, first.getInterestPart());
        assertEquals(7_916_667L, first.getTotal());
        assertEquals(P - 4_166_667L, first.getBalanceAfter());
    }

    @Test
    public void reducing_interestIsOpeningBalanceTimesPeriodRate() {
        List<Installment> list = schedule(terms(P, 9, 10, RepaymentMethod.REDUCING_BALANCE, RepaymentFrequency.MONTHLY));
        long opening = P;
        for (Installment installment : list) {
            assertEquals(Math.round(opening * 0.0075), installment.getInterestPart());
            opening = installment.getBalanceAfter();
        }
    }

    @Test
    public void reducing_totalsDecreaseAndLastInstallmentAbsorbsRounding() {
        List<Installment> list = schedule(terms(P, 9, 10, RepaymentMethod.REDUCING_BALANCE, RepaymentFrequency.MONTHLY));
        assertEquals(120, list.size());
        for (int i = 1; i < list.size(); i++) {
            assertTrue(list.get(i).getTotal() <= list.get(i - 1).getTotal());
        }
        Installment last = list.get(119);
        assertEquals(P - 119 * 4_166_667L, last.getPrincipalPart());
        assertEquals(0L, last.getBalanceAfter());
    }

    @Test
    public void reducing_totalInterestMatchesClosedFormWithinRounding() {
        // 850 triệu, 8,5%/năm, 20 năm: Figma ghi tổng lãi 725.510.417 ₫ (công thức P x r x (n + 1) / 2)
        List<Installment> list = schedule(terms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY));
        assertEquals(9_562_500L, list.get(0).getTotal());
        assertEquals(725_510_417L, LoanSchedulers.totalInterest(list), 1_000L);
    }

    // ---- Niên kim ----

    @Test
    public void annuity_paymentIsAboutSixPointThreeThreeMillionAndEqualExceptLast() {
        List<Installment> list = schedule(terms(P, 9, 10, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY));
        double r = 0.09 / 12;
        long expected = Math.round(P * r / (1 - Math.pow(1 + r, -120)));
        assertTrue(expected > 6_320_000L && expected < 6_340_000L);
        assertEquals(120, list.size());
        for (int i = 0; i < list.size() - 1; i++) {
            assertEquals("kỳ " + (i + 1), expected, list.get(i).getTotal());
        }
        // Kỳ cuối chỉ lệch vài đồng do làm tròn
        assertEquals(expected, list.get(119).getTotal(), 200);
    }

    @Test
    public void annuity_principalGrowsAsInterestShrinks() {
        List<Installment> list = schedule(terms(P, 9, 10, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY));
        assertTrue(list.get(1).getPrincipalPart() > list.get(0).getPrincipalPart());
        assertTrue(list.get(1).getInterestPart() < list.get(0).getInterestPart());
        assertEquals(3_750_000L, list.get(0).getInterestPart());
    }

    @Test
    public void annuity_zeroRateSplitsEvenly() {
        List<Installment> list = schedule(terms(120_000_000L, 0, 10, RepaymentMethod.ANNUITY,
                RepaymentFrequency.MONTHLY));
        for (Installment installment : list) {
            assertEquals(1_000_000L, installment.getTotal());
            assertEquals(0L, installment.getInterestPart());
        }
        assertEquals(0L, list.get(119).getBalanceAfter());
    }

    // ---- Bất biến chung cho cả hai phương pháp, mọi kỳ trả ----

    @Test
    public void invariants_holdForAllMethodsAndFrequencies() {
        long[] principals = {500_000_000L, 850_000_000L, 1_234_567_891L, 10_000_000L, 100L};
        double[] rates = {0, 3.9, 9, 8.5, 12.75};
        int[] years = {1, 5, 10, 20, 30};
        for (RepaymentMethod method : RepaymentMethod.values()) {
            for (RepaymentFrequency frequency : RepaymentFrequency.values()) {
                for (int i = 0; i < principals.length; i++) {
                    LoanTerms t = terms(principals[i], rates[i], years[i], method, frequency);
                    assertInvariants(t, schedule(t));
                }
            }
        }
    }

    private static void assertInvariants(LoanTerms t, List<Installment> list) {
        String label = t.getMethod() + "/" + t.getFrequency() + "/" + t.getPrincipal() + "/" + t.getTermYears();
        assertEquals(label, t.getPeriodCount(), list.size());
        long sumPrincipal = 0;
        long previousBalance = t.getPrincipal();
        for (int i = 0; i < list.size(); i++) {
            Installment installment = list.get(i);
            assertEquals(label, i + 1, installment.getNo());
            assertEquals(label, InstallmentStatus.PENDING, installment.getStatus());
            assertTrue(label, installment.getPrincipalPart() >= 0);
            assertTrue(label, installment.getInterestPart() >= 0);
            assertEquals(label, installment.getPrincipalPart() + installment.getInterestPart(), installment.getTotal());
            assertEquals(label, previousBalance - installment.getPrincipalPart(), installment.getBalanceAfter());
            assertTrue(label, installment.getBalanceAfter() >= 0);
            sumPrincipal += installment.getPrincipalPart();
            previousBalance = installment.getBalanceAfter();
        }
        assertEquals(label, t.getPrincipal(), sumPrincipal);
        assertEquals(label, 0L, list.get(list.size() - 1).getBalanceAfter());
    }

    @Test
    public void tinyPrincipal_neverGoesNegative() {
        LoanTerms t = terms(100L, 9, 10, RepaymentMethod.REDUCING_BALANCE, RepaymentFrequency.MONTHLY);
        List<Installment> list = schedule(t);
        long sum = 0;
        for (Installment installment : list) {
            assertTrue(installment.getBalanceAfter() >= 0);
            sum += installment.getPrincipalPart();
        }
        assertEquals(100L, sum);
    }

    // ---- Số kỳ và ngày đến hạn ----

    @Test
    public void monthly_tenYearsGivesOneHundredTwentyPeriodsDueEachMonth() {
        List<Installment> list = schedule(terms(P, 9, 10, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY));
        assertEquals(120, list.size());
        assertEquals(LocalDate.of(2026, 11, 15), list.get(0).getDueDate());
        assertEquals(LocalDate.of(2026, 12, 15), list.get(1).getDueDate());
        assertEquals(LocalDate.of(2036, 10, 15), list.get(119).getDueDate());
    }

    @Test
    public void biweekly_tenYearsGivesTwoHundredSixtyPeriodsDueEveryTwoWeeks() {
        for (RepaymentMethod method : RepaymentMethod.values()) {
            List<Installment> list = schedule(terms(P, 9, 10, method, RepaymentFrequency.BIWEEKLY));
            assertEquals(260, list.size());
            assertEquals(START.plusWeeks(2), list.get(0).getDueDate());
            assertEquals(START.plusWeeks(4), list.get(1).getDueDate());
            assertEquals(START.plusWeeks(2L * 260), list.get(259).getDueDate());
        }
    }

    @Test
    public void biweekly_usesAnnualRateOver26() {
        List<Installment> list = schedule(terms(P, 9, 10, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.BIWEEKLY));
        // 500.000.000 x 9% / 26 = 1.730.769,23
        assertEquals(1_730_769L, list.get(0).getInterestPart());
        // Gốc = P / 260 = 1.923.076,92
        assertEquals(1_923_077L, list.get(0).getPrincipalPart());
    }

    @Test
    public void monthly_dueDatesDoNotDriftAfterShortMonths() {
        LoanTerms t = new LoanTerms(P, 9, 1, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY,
                LocalDate.of(2026, 1, 31));
        List<Installment> list = schedule(t);
        assertEquals(LocalDate.of(2026, 2, 28), list.get(0).getDueDate());
        assertEquals(LocalDate.of(2026, 3, 31), list.get(1).getDueDate());
        assertEquals(LocalDate.of(2026, 4, 30), list.get(2).getDueDate());
    }

    // ---- Factory và điều khoản ----

    @Test
    public void factory_picksSchedulerByMethod() {
        assertTrue(LoanSchedulers.forMethod(RepaymentMethod.REDUCING_BALANCE) instanceof ReducingBalanceScheduler);
        assertTrue(LoanSchedulers.forMethod(RepaymentMethod.ANNUITY) instanceof AnnuityScheduler);
    }

    @Test
    public void scheduleIsUnmodifiable() {
        List<Installment> list = schedule(terms(P, 9, 1, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY));
        try {
            list.clear();
            org.junit.Assert.fail("Lịch trả nợ phải bất biến");
        } catch (UnsupportedOperationException expected) {
            // đúng
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void terms_rejectNonPositivePrincipal() {
        terms(0, 9, 10, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY);
    }

    @Test(expected = IllegalArgumentException.class)
    public void terms_rejectNegativeRate() {
        terms(P, -1, 10, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY);
    }

    @Test(expected = IllegalArgumentException.class)
    public void terms_rejectZeroYears() {
        terms(P, 9, 0, RepaymentMethod.ANNUITY, RepaymentFrequency.MONTHLY);
    }
}
