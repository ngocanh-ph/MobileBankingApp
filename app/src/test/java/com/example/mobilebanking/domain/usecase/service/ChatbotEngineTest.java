package com.example.mobilebanking.domain.usecase.service;

import com.example.mobilebanking.domain.model.service.ChatIntent;
import com.example.mobilebanking.domain.model.service.ChatLink;
import com.example.mobilebanking.domain.model.service.ChatReply;
import com.example.mobilebanking.domain.repository.service.ChatDataProvider;
import com.example.mobilebanking.domain.repository.service.LlmIntentClient;
import com.example.mobilebanking.domain.rules.service.NoopLlmClient;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.testing.MockBranchRepository;
import com.example.mobilebanking.domain.rules.service.BranchDistance;
import com.example.mobilebanking.domain.rules.service.BranchFinder;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.InterestRate;
import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.model.banking.Transaction;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ChatbotEngineTest {

    private static final String UID = "cus-0901234567";

    /** Số liệu giả cố định; đếm số lần bị hỏi để chắc chắn câu "không hiểu" không đụng dữ liệu. */
    private static final class FakeData implements ChatDataProvider {
        int calls;

        @NonNull
        @Override
        public String userGivenName() {
            calls++;
            return "Ngọc Anh";
        }

        @NonNull
        @Override
        public List<Account> accounts() {
            calls++;
            return Arrays.asList(
                    Account.checking("3344345334", UID, "Thanh toán chính", 4_055_000L),
                    Account.saving("5566001122", UID, "Tiết kiệm", 50_000_000L, 5.2, 6, LocalDate.of(2027, 4, 17)));
        }

        @NonNull
        @Override
        public List<Transaction> recentTransactions(int limit) {
            calls++;
            Transaction out = new Transaction.Builder("t1", "3344345334", Transaction.Type.BILL_PAYMENT,
                    Transaction.Direction.OUT, "Thanh toán tiền điện", 150_000L, Transaction.Status.SUCCESS,
                    Instant.parse("2026-10-16T03:00:00Z")).build();
            return Collections.singletonList(out);
        }

        @NonNull
        @Override
        public List<InterestRate> savingRates() {
            calls++;
            Instant now = Instant.parse("2026-10-16T03:00:00Z");
            return Arrays.asList(new InterestRate(3, 4.6, "off", now), new InterestRate(6, 5.2, "off", now),
                    new InterestRate(12, 5.8, "off", now));
        }

        @Nullable
        @Override
        public BranchDistance nearestBranch() {
            calls++;
            return BranchFinder.nearest(new MockBranchRepository().getBranchesNow(), new LatLng(10.7329, 106.6997));
        }
    }

    private final FakeData data = new FakeData();
    private final ChatbotEngine engine = new ChatbotEngine(data, new NoopLlmClient());

    private ChatIntent intent(String text) {
        return engine.detectIntent(text);
    }

    // ---- Có dấu ----

    @Test
    public void withDiacritics_allIntents() {
        assertEquals(ChatIntent.BALANCE, intent("Cho mình xem số dư tài khoản"));
        assertEquals(ChatIntent.RECENT_TRANSACTIONS, intent("Giao dịch gần đây của tôi"));
        assertEquals(ChatIntent.TRANSFER, intent("Hướng dẫn chuyển tiền cho bạn"));
        assertEquals(ChatIntent.PHONE_TOPUP, intent("Nạp tiền điện thoại 100k"));
        assertEquals(ChatIntent.BILL_PAYMENT, intent("Thanh toán hóa đơn tiền nước"));
        assertEquals(ChatIntent.NEAREST_BRANCH, intent("Chi nhánh gần nhất ở đâu?"));
        assertEquals(ChatIntent.SAVING_RATES, intent("Lãi suất tiết kiệm 6 tháng là bao nhiêu?"));
        assertEquals(ChatIntent.LOAN, intent("Tôi muốn hỏi về khoản vay"));
        assertEquals(ChatIntent.GREETING, intent("Xin chào"));
    }

    // ---- Không dấu, sai hoa thường, dấu câu ----

    @Test
    public void withoutDiacritics_sameIntents() {
        assertEquals(ChatIntent.BALANCE, intent("cho minh xem so du tai khoan"));
        assertEquals(ChatIntent.RECENT_TRANSACTIONS, intent("giao dich gan day cua toi"));
        assertEquals(ChatIntent.TRANSFER, intent("huong dan chuyen tien cho ban"));
        assertEquals(ChatIntent.PHONE_TOPUP, intent("nap tien dien thoai 100k"));
        assertEquals(ChatIntent.BILL_PAYMENT, intent("thanh toan hoa don tien nuoc"));
        assertEquals(ChatIntent.NEAREST_BRANCH, intent("chi nhanh gan nhat o dau"));
        assertEquals(ChatIntent.SAVING_RATES, intent("lai suat tiet kiem 6 thang la bao nhieu"));
        assertEquals(ChatIntent.LOAN, intent("toi muon hoi ve khoan vay"));
        assertEquals(ChatIntent.GREETING, intent("xin chao"));
    }

    @Test
    public void caseAndPunctuationDoNotMatter() {
        assertEquals(ChatIntent.BALANCE, intent("SỐ DƯ!!!"));
        assertEquals(ChatIntent.NEAREST_BRANCH, intent("  Chi   nhánh...  gần nhất??  "));
    }

    // ---- Viết tắt ----

    @Test
    public void abbreviations() {
        assertEquals(ChatIntent.BALANCE, intent("xem sd"));
        assertEquals(ChatIntent.RECENT_TRANSACTIONS, intent("xem gd"));
        assertEquals(ChatIntent.TRANSFER, intent("cách ck"));
        assertEquals(ChatIntent.TRANSFER, intent("ck tiền cho bạn"));
        assertEquals(ChatIntent.PHONE_TOPUP, intent("nap dt"));
        assertEquals(ChatIntent.NEAREST_BRANCH, intent("cn gần nhất"));
        assertEquals(ChatIntent.NEAREST_BRANCH, intent("atm"));
        assertEquals(ChatIntent.SAVING_RATES, intent("ls tiết kiệm"));
        assertEquals(ChatIntent.GREETING, intent("hi"));
    }

    @Test
    public void phoneTopupBeatsElectricityBill_whenSentenceHasTienDienThoai() {
        assertEquals(ChatIntent.PHONE_TOPUP, intent("nạp tiền điện thoại"));
        assertEquals(ChatIntent.BILL_PAYMENT, intent("đóng tiền điện tháng này"));
    }

    @Test
    public void loanInterestIsLoanNotSavingRate() {
        assertEquals(ChatIntent.LOAN, intent("lãi suất vay là bao nhiêu"));
    }

    @Test
    public void greetingWithRealQuestion_prefersTheQuestion() {
        assertEquals(ChatIntent.BALANCE, intent("chào bạn cho mình xem số dư"));
    }

    // ---- Câu không liên quan ----

    @Test
    public void unrelatedSentences_areUnknown() {
        assertEquals(ChatIntent.UNKNOWN, intent("Hôm nay trời đẹp quá"));
        assertEquals(ChatIntent.UNKNOWN, intent("Bạn thích ăn phở hay bún?"));
        assertEquals(ChatIntent.UNKNOWN, intent("asdf qwer"));
        assertEquals(ChatIntent.UNKNOWN, intent(""));
        assertEquals(ChatIntent.UNKNOWN, intent("   ?!  "));
        assertEquals(ChatIntent.UNKNOWN, intent("tk")); // một từ viết tắt đơn lẻ chưa đủ tin
    }

    @Test
    public void wordsContainingKeywordsAsSubstrings_doNotFalseMatch() {
        // "chi" trong "chiều", "sim" trong "simple", "hi" trong "thích": phải khớp theo ranh giới từ
        assertEquals(ChatIntent.UNKNOWN, intent("chiều nay thích simple thôi"));
    }

    // ---- Trả lời và deep link ----

    @Test
    public void balanceReply_listsAccountsFromProvider_withMaskedNumbersAndAccountsLink() {
        ChatReply reply = engine.reply("số dư của tôi");
        assertEquals(ChatIntent.BALANCE, reply.getIntent());
        assertEquals(ChatLink.ACCOUNTS, reply.getLink());
        assertEquals(2, reply.getRows().size());
        assertTrue(reply.getRows().get(0).getLabel().contains("5334"));
        assertFalse(reply.getRows().get(0).getLabel().contains("3344345334"));
        assertEquals("4.055.000 ₫", reply.getRows().get(0).getValue());
    }

    @Test
    public void recentTransactionsReply_showsSignedAmounts() {
        ChatReply reply = engine.reply("giao dịch gần đây");
        assertEquals(1, reply.getRows().size());
        assertEquals("Thanh toán tiền điện", reply.getRows().get(0).getLabel());
        assertEquals("−150.000 ₫", reply.getRows().get(0).getValue());
    }

    @Test
    public void deepLinks_matchIntent() {
        assertEquals(ChatLink.TRANSFER, engine.reply("chuyển tiền").getLink());
        assertEquals(ChatLink.PHONE_TOPUP, engine.reply("nạp điện thoại").getLink());
        assertEquals(ChatLink.BILL_PAYMENT, engine.reply("thanh toán hóa đơn").getLink());
        assertEquals(ChatLink.BRANCH_MAP, engine.reply("chi nhánh gần nhất").getLink());
        assertNotNull(engine.reply("chi nhánh gần nhất").getLinkLabel());
    }

    @Test
    public void nearestBranchReply_mentionsBranchNameAndDistance() {
        ChatReply reply = engine.reply("chi nhánh gần nhất");
        assertTrue(reply.getContent().contains("CN Quận 7"));
        assertTrue(reply.getContent().contains(" m"));
    }

    @Test
    public void savingRatesReply_hasOneRowPerTerm_likeFigmaTable() {
        ChatReply reply = engine.reply("lãi suất tiết kiệm 6 tháng là bao nhiêu?");
        assertEquals(3, reply.getRows().size());
        assertEquals("6 tháng", reply.getRows().get(1).getLabel());
        assertEquals("5,2%", reply.getRows().get(1).getValue());
        assertEquals(ChatLink.SAVING_DETAIL, reply.getLink());
        assertEquals("5566001122", reply.getLinkArg());
    }

    private ChatbotEngine engineOn(String date) {
        return new ChatbotEngine(data, new NoopLlmClient(), java.time.Clock.fixed(
                Instant.parse(date + "T03:00:00Z"), java.time.ZoneOffset.UTC));
    }

    @Test
    public void recentTransactionsLinksToHistory() {
        assertEquals(ChatLink.HISTORY, engine.reply("giao dịch gần đây").getLink());
    }

    @Test
    public void thisMonthTransactions_summarizeTheMonthAndLinkToFilteredHistory() {
        ChatReply reply = engineOn("2026-10-26").reply("xem giao dịch trong tháng này");
        assertEquals(ChatIntent.RECENT_TRANSACTIONS, reply.getIntent());
        assertEquals(ChatLink.HISTORY_THIS_MONTH, reply.getLink());
        assertEquals("1", reply.getRows().get(0).getValue());
        assertEquals("−150.000 ₫", reply.getRows().get(2).getValue());
    }

    @Test
    public void thisMonthTransactions_emptyMonthStillLinksToFilteredHistory() {
        ChatReply reply = engineOn("2026-11-02").reply("giao dịch tháng này");
        assertTrue(reply.getRows().isEmpty());
        assertEquals(ChatLink.HISTORY_THIS_MONTH, reply.getLink());
    }

    @Test
    public void billPaymentWithThisMonth_isStillBillPayment() {
        assertEquals(ChatIntent.BILL_PAYMENT, intent("đóng tiền điện tháng này"));
    }

    @Test
    public void dailyLimitIntent_showsRemainingTodayWithoutLink() {
        assertEquals(ChatIntent.DAILY_LIMIT, intent("hạn mức hôm nay của tôi còn bao nhiêu"));
        assertEquals(ChatIntent.DAILY_LIMIT, intent("han muc chuyen khoan"));
        assertEquals(ChatIntent.DAILY_LIMIT, intent("hôm nay chuyển tối đa được bao nhiêu"));
        ChatReply reply = engineOn("2026-10-26").reply("hạn mức hôm nay");
        assertNull(reply.getLink());
        assertEquals(2, reply.getRows().size()); // chỉ tài khoản thanh toán, không tính sổ tiết kiệm
        assertTrue(reply.getRows().get(0).getLabel().contains("5334"));
    }

    @Test
    public void loanReply_sayingOfficersCreateLoans_andPointsToBranchesWhenNoLoan() {
        ChatReply reply = engine.reply("khoản vay");
        assertEquals(ChatIntent.LOAN, reply.getIntent());
        assertTrue(reply.getContent().contains("cán bộ"));
        assertEquals(ChatLink.BRANCH_MAP, reply.getLink());
    }

    @Test
    public void welcome_greetsByName() {
        assertTrue(engine.welcome().getContent().startsWith("Chào Ngọc Anh!"));
    }

    @Test
    public void unknownReply_isPoliteAndTouchesNoUserData() {
        FakeData fresh = new FakeData();
        ChatReply reply = new ChatbotEngine(fresh, new NoopLlmClient()).reply("hôm nay trời đẹp quá");
        assertEquals(ChatIntent.UNKNOWN, reply.getIntent());
        assertNull(reply.getLink());
        assertEquals(0, fresh.calls);
    }

    // ---- Lớp 2 (LLM) ----

    @Test
    public void llmIsAskedOnlyWhenRulesFail_andOnlyWithDigitsMasked() {
        final List<String> received = new ArrayList<>();
        LlmIntentClient spy = question -> {
            received.add(question);
            return ChatIntent.BALANCE;
        };
        ChatbotEngine withLlm = new ChatbotEngine(data, spy);

        withLlm.reply("xem sd"); // luật đã hiểu: không được gọi LLM
        assertTrue(received.isEmpty());

        ChatReply reply = withLlm.reply("tien con lai o stk 3344345334 cua toi nhi?");
        assertEquals(1, received.size());
        assertFalse(received.get(0).matches(".*\\d.*"));
        assertEquals("tien con lai o stk # cua toi nhi?", received.get(0));
        assertEquals(ChatIntent.BALANCE, reply.getIntent()); // ý do LLM chọn, số liệu vẫn lấy tại máy
    }

    @Test
    public void llmReturningNullOrThrowing_fallsBackToUnknownReply() {
        ChatbotEngine nullLlm = new ChatbotEngine(data, q -> null);
        assertEquals(ChatIntent.UNKNOWN, nullLlm.reply("blah blah").getIntent());
        ChatbotEngine brokenLlm = new ChatbotEngine(data, q -> {
            throw new IllegalStateException("hết hạn mức");
        });
        assertEquals(ChatIntent.UNKNOWN, brokenLlm.reply("blah blah").getIntent());
    }

    @Test
    public void noopLlm_neverClassifies() {
        assertNull(new NoopLlmClient().classify("bất kỳ"));
    }
}
