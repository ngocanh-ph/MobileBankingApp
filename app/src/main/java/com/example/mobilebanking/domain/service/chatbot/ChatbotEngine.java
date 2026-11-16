package com.example.mobilebanking.domain.service.chatbot;

import androidx.annotation.NonNull;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Percent;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.port.ChatDataProvider;
import com.example.mobilebanking.domain.port.LlmIntentClient;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.domain.service.map.BranchDistance;
import com.example.mobilebanking.domain.service.map.RouteFormat;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Chatbot theo luật (lớp 1, Architecture mục 6), thuần Java. Chuẩn hóa câu (chữ thường, bỏ dấu, bỏ ký tự lạ), chấm điểm
 * từ khóa và mẫu câu cho từng ý định, chọn ý điểm cao nhất. Không đủ điểm thì hỏi lớp 2 ({@link LlmIntentClient}) với câu
 * đã che mọi dãy chữ số; vẫn không hiểu thì trả câu gợi ý. Số liệu lấy từ {@link ChatDataProvider} và chỉ ghép tại máy.
 */
public class ChatbotEngine {

    /** Điểm tối thiểu để tin một ý định (một từ viết tắt đơn lẻ chưa đủ). */
    static final int MIN_SCORE = 2;
    private static final int RECENT_LIMIT = 3;

    private static final Map<ChatIntent, Object[]> KEYWORDS = new EnumMap<>(ChatIntent.class);

    static {
        // Cụm nhiều từ khớp theo ranh giới từ; mỗi cụm kèm điểm. Từ viết tắt (sd, ck, ls, cn, gd, dt, tk) là một từ riêng.
        KEYWORDS.put(ChatIntent.BALANCE, new Object[]{
                "so du", 3, "sd", 2, "bao nhieu tien", 2, "con bao nhieu", 2, "tai khoan", 1, "tk", 1, "balance", 2,
                "tien trong", 1});
        KEYWORDS.put(ChatIntent.RECENT_TRANSACTIONS, new Object[]{
                "giao dich", 3, "gd", 2, "lich su", 3, "sao ke", 2, "vua chi", 2, "da chi", 2, "chi tieu", 1,
                "vua nhan", 2, "transaction", 2});
        KEYWORDS.put(ChatIntent.TRANSFER, new Object[]{
                "chuyen tien", 4, "chuyen khoan", 4, "ck", 3, "chuyen", 2, "gui tien", 2, "chuyen cho", 2,
                "transfer", 3});
        KEYWORDS.put(ChatIntent.PHONE_TOPUP, new Object[]{
                "dien thoai", 3, "nap the", 3, "nap tien dt", 4, "nap dt", 4, "top up", 3, "topup", 3, "dt", 2,
                "sim", 2, "nap", 1, "cuoc", 1});
        KEYWORDS.put(ChatIntent.BILL_PAYMENT, new Object[]{
                "hoa don", 3, "tien dien", 2, "tien nuoc", 3, "thanh toan", 2, "dong tien", 1, "evn", 2,
                "internet", 1, "wifi", 1, "nuoc", 1});
        KEYWORDS.put(ChatIntent.NEAREST_BRANCH, new Object[]{
                "chi nhanh", 4, "cn", 3, "atm", 3, "gan nhat", 2, "dia chi", 2, "phong giao dich", 3, "o dau", 1,
                "chi duong", 2, "gan day", 1, "branch", 3});
        KEYWORDS.put(ChatIntent.SAVING_RATES, new Object[]{
                "lai suat", 4, "ls", 3, "tiet kiem", 3, "ky han", 2, "gui tiet kiem", 4, "lai", 1, "interest", 2});
        KEYWORDS.put(ChatIntent.LOAN, new Object[]{
                "khoan vay", 4, "vay von", 3, "vay tien", 3, "vay", 2, "tra no", 3, "du no", 2, "the chap", 3,
                "lai suat vay", 5, "loan", 2});
        KEYWORDS.put(ChatIntent.DAILY_LIMIT, new Object[]{
                "han muc", 5, "han muc chuyen", 4, "gioi han", 3, "chuyen toi da", 5, "toi da", 2, "con duoc chuyen", 4, "con chuyen duoc", 4});
        KEYWORDS.put(ChatIntent.FLIGHT, new Object[]{
                "ve may bay", 5, "may bay", 3, "chuyen bay", 4, "dat ve bay", 4, "bay", 1, "flight", 3});
        KEYWORDS.put(ChatIntent.MOVIE, new Object[]{
                "ve phim", 5, "xem phim", 4, "phim", 3, "rap chieu", 3, "rap", 1, "dat ghe", 3, "movie", 3});
        KEYWORDS.put(ChatIntent.HOTEL, new Object[]{
                "khach san", 5, "dat phong", 4, "phong khach san", 5, "nghi duong", 2, "hotel", 3});
        KEYWORDS.put(ChatIntent.SHOPPING, new Object[]{
                "shopee", 4, "lazada", 4, "tiki", 4, "don hang", 4, "mua sam", 4, "thanh toan don", 3,
                "mua hang", 3});
        KEYWORDS.put(ChatIntent.GREETING, new Object[]{
                "xin chao", 3, "chao", 2, "hello", 3, "hi", 2, "hey", 2, "alo", 2, "good morning", 3});
    }

    private final ChatDataProvider data;
    private final LlmIntentClient llm;
    private final Clock clock;

    public ChatbotEngine(@NonNull ChatDataProvider data, @NonNull LlmIntentClient llm) {
        this(data, llm, Clock.system(DateUtils.VIETNAM));
    }

    /** {@code clock} cho các câu theo thời gian (giao dịch tháng này, hạn mức hôm nay); ngày tính theo giờ Việt Nam. */
    public ChatbotEngine(@NonNull ChatDataProvider data, @NonNull LlmIntentClient llm, @NonNull Clock clock) {
        this.data = data;
        this.llm = llm;
        this.clock = clock;
    }

    /** Chuẩn hóa: bỏ dấu, chữ thường, ký tự không phải chữ/số thành khoảng trắng. */
    @NonNull
    static String normalize(@NonNull String text) {
        String plain = TextNormalizer.forSearch(text);
        return plain.replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Chỉ dùng cho lớp LLM: che mọi dãy chữ số (số tài khoản, số tiền, số điện thoại) trước khi rời máy. */
    @NonNull
    static String sanitizeForLlm(@NonNull String text) {
        return text.replaceAll("\\d+", "#");
    }

    /** Nhận diện ý định bằng luật; UNKNOWN nếu không ý nào đủ điểm. */
    @NonNull
    public ChatIntent detectIntent(@NonNull String message) {
        String padded = " " + normalize(message) + " ";
        ChatIntent best = ChatIntent.UNKNOWN;
        int bestScore = 0;
        for (Map.Entry<ChatIntent, Object[]> entry : KEYWORDS.entrySet()) {
            Object[] table = entry.getValue();
            int score = 0;
            for (int i = 0; i < table.length; i += 2) {
                if (padded.contains(" " + table[i] + " ")) {
                    score += (Integer) table[i + 1];
                }
            }
            if (score > bestScore) { // thắng chặt: hòa điểm thì giữ ý khai báo trước
                bestScore = score;
                best = entry.getKey();
            }
        }
        return bestScore >= MIN_SCORE ? best : ChatIntent.UNKNOWN;
    }

    /** Trả lời một câu hỏi của người dùng. */
    @NonNull
    public ChatReply reply(@NonNull String message) {
        ChatIntent intent = detectIntent(message);
        if (intent == ChatIntent.UNKNOWN) {
            ChatIntent fromLlm = null;
            try {
                fromLlm = llm.classify(sanitizeForLlm(message));
            } catch (RuntimeException ignored) {
                // Lớp LLM lỗi thì coi như không hiểu, không làm hỏng cuộc trò chuyện
            }
            if (fromLlm != null) {
                intent = fromLlm;
            }
        }
        return build(intent, message);
    }

    /** Lời chào mở đầu của trợ lý (Figma: "Chào Ngọc Anh! Mình là trợ lý MAV..."). */
    @NonNull
    public ChatReply welcome() {
        String name = data.userGivenName();
        String hello = name.isEmpty() ? "Chào bạn!" : "Chào " + name + "!";
        return ChatReply.text(ChatIntent.GREETING,
                hello + " Mình là trợ lý MAV. Bạn muốn hỏi về lãi suất, số dư hay hướng dẫn giao dịch?");
    }

    @NonNull
    private ChatReply build(@NonNull ChatIntent intent, @NonNull String message) {
        switch (intent) {
            case BALANCE:
                return balance();
            case RECENT_TRANSACTIONS:
                return asksThisMonth(message) ? transactionsThisMonth() : recentTransactions();
            case DAILY_LIMIT:
                return dailyLimit();
            case TRANSFER:
                return ChatReply.withLink(intent,
                        "Để chuyển tiền: chọn người nhận, nhập số tiền rồi xác nhận bằng Smart OTP. Giao dịch lớn "
                                + "hoặc trên thiết bị mới sẽ cần xác thực khuôn mặt.",
                        new ArrayList<ChatReply.Row>(), ChatLink.TRANSFER, "Chuyển tiền ngay");
            case PHONE_TOPUP:
                return ChatReply.withLink(intent,
                        "Bạn có thể nạp tiền điện thoại trả trước hoặc mua thẻ cào ngay trong mục Tiện ích.",
                        new ArrayList<ChatReply.Row>(), ChatLink.PHONE_TOPUP, "Nạp điện thoại");
            case BILL_PAYMENT:
                return ChatReply.withLink(intent,
                        "Mình giúp bạn tra cứu và thanh toán hóa đơn điện, nước chỉ với mã khách hàng.",
                        new ArrayList<ChatReply.Row>(), ChatLink.BILL_PAYMENT, "Thanh toán hóa đơn");
            case NEAREST_BRANCH:
                return nearestBranch();
            case SAVING_RATES:
                return savingRates();
            case LOAN:
                return loan();
            case FLIGHT:
                return ChatReply.withLink(intent,
                        "Bạn có thể tìm và mua vé máy bay (một chiều hoặc khứ hồi) ngay trong mục Tiện ích.",
                        new ArrayList<ChatReply.Row>(), ChatLink.FLIGHT, "Mua vé máy bay");
            case MOVIE:
                return ChatReply.withLink(intent,
                        "Bạn chọn rạp, suất chiếu và ghế rồi thanh toán vé xem phim trong mục Tiện ích.",
                        new ArrayList<ChatReply.Row>(), ChatLink.MOVIE, "Đặt vé xem phim");
            case HOTEL:
                return ChatReply.withLink(intent,
                        "Bạn có thể tìm kiếm và đặt phòng khách sạn trong mục Tiện ích.",
                        new ArrayList<ChatReply.Row>(), ChatLink.HOTEL, "Đặt phòng khách sạn");
            case SHOPPING:
                return ChatReply.withLink(intent,
                        "Bạn thanh toán đơn hàng Shopee, Lazada, Tiki bằng mã đơn trong mục Tiện ích.",
                        new ArrayList<ChatReply.Row>(), ChatLink.UTILITIES, "Thanh toán đơn hàng");
            case GREETING:
                return ChatReply.text(intent, "Chào bạn! Mình có thể giúp về số dư, giao dịch, chuyển tiền, tiện ích, "
                        + "chi nhánh, lãi suất hoặc khoản vay.");
            default:
                return ChatReply.text(ChatIntent.UNKNOWN, "Mình chưa hiểu ý bạn lắm. Bạn thử hỏi về số dư, giao dịch "
                        + "gần đây, cách chuyển tiền, chi nhánh gần nhất hoặc lãi suất tiết kiệm nhé.");
        }
    }

    private ChatReply balance() {
        List<Account> accounts = data.accounts();
        if (accounts.isEmpty()) {
            return ChatReply.text(ChatIntent.BALANCE, "Mình chưa thấy tài khoản nào của bạn.");
        }
        List<ChatReply.Row> rows = new ArrayList<>();
        for (Account account : accounts) {
            rows.add(new ChatReply.Row(account.getName() + " " + mask(account.getNumber()),
                    Money.format(account.getBalance())));
        }
        return ChatReply.withLink(ChatIntent.BALANCE, "Đây là số dư các tài khoản của bạn:", rows,
                ChatLink.ACCOUNTS, "Xem tài khoản");
    }

    private ChatReply recentTransactions() {
        List<Transaction> transactions = data.recentTransactions(RECENT_LIMIT);
        if (transactions.isEmpty()) {
            return ChatReply.text(ChatIntent.RECENT_TRANSACTIONS, "Bạn chưa có giao dịch nào gần đây.");
        }
        List<ChatReply.Row> rows = new ArrayList<>();
        for (Transaction transaction : transactions) {
            boolean incoming = transaction.getDirection() == Transaction.Direction.IN;
            rows.add(new ChatReply.Row(transaction.getDescription(),
                    Money.formatSigned(transaction.getAmount(), incoming)));
        }
        return ChatReply.withLink(ChatIntent.RECENT_TRANSACTIONS, "Các giao dịch gần đây của bạn:", rows,
                ChatLink.HISTORY, "Xem lịch sử giao dịch");
    }

    /** "tháng này", "trong tháng", "tháng nay" (gõ nhanh): hỏi giao dịch của tháng hiện tại. */
    private static boolean asksThisMonth(@NonNull String message) {
        String padded = " " + normalize(message) + " ";
        return padded.contains(" thang nay ") || padded.contains(" trong thang ");
    }

    private ChatReply transactionsThisMonth() {
        LocalDate today = LocalDate.now(clock);
        long in = 0;
        long out = 0;
        int count = 0;
        for (Transaction transaction : data.recentTransactions(Integer.MAX_VALUE)) {
            LocalDate day = DateUtils.toLocalDate(transaction.getCreatedAt());
            if (day.getYear() != today.getYear() || day.getMonth() != today.getMonth()) {
                continue;
            }
            count++;
            if (transaction.getDirection() == Transaction.Direction.IN) {
                in += transaction.getAmount();
            } else {
                out += transaction.getAmount();
            }
        }
        if (count == 0) {
            return ChatReply.withLink(ChatIntent.RECENT_TRANSACTIONS, "Tháng này bạn chưa có giao dịch nào.",
                    new ArrayList<ChatReply.Row>(), ChatLink.HISTORY_THIS_MONTH, "Xem giao dịch trong tháng");
        }
        List<ChatReply.Row> rows = new ArrayList<>();
        rows.add(new ChatReply.Row("Số giao dịch", String.valueOf(count)));
        rows.add(new ChatReply.Row("Tiền vào", Money.formatSigned(in, true)));
        rows.add(new ChatReply.Row("Tiền ra", Money.formatSigned(out, false)));
        return ChatReply.withLink(ChatIntent.RECENT_TRANSACTIONS, "Tổng hợp giao dịch trong tháng này của bạn:", rows,
                ChatLink.HISTORY_THIS_MONTH, "Xem giao dịch trong tháng");
    }

    private ChatReply dailyLimit() {
        LocalDate today = LocalDate.now(clock);
        List<ChatReply.Row> rows = new ArrayList<>();
        for (Account account : data.accounts()) {
            if (account.getType() != AccountType.CHECKING) {
                continue;
            }
            long left = Math.max(0, account.getDailyLimit() - account.getEffectiveDailyUsed(today));
            rows.add(new ChatReply.Row("Còn được chuyển hôm nay · " + mask(account.getNumber()), Money.format(left)));
            rows.add(new ChatReply.Row("Tối đa mỗi giao dịch · " + mask(account.getNumber()),
                    Money.format(account.getPerTxnLimit())));
        }
        if (rows.isEmpty()) {
            return ChatReply.text(ChatIntent.DAILY_LIMIT, "Mình chưa thấy tài khoản thanh toán nào của bạn.");
        }
        return ChatReply.withRows(ChatIntent.DAILY_LIMIT, "Hạn mức giao dịch hôm nay của bạn:", rows);
    }

    private ChatReply nearestBranch() {
        BranchDistance nearest = data.nearestBranch();
        if (nearest == null) {
            return ChatReply.text(ChatIntent.NEAREST_BRANCH, "Hiện chưa có thông tin chi nhánh.");
        }
        String content = String.format(Locale.ROOT, "Điểm giao dịch gần bạn nhất là %s, %s khoảng %s (%s).",
                nearest.getBranch().getName(), nearest.isWalking() ? "đi bộ" : "cách",
                RouteFormat.distance(nearest.getMeters()), nearest.getBranch().getAddress());
        return ChatReply.withLink(ChatIntent.NEAREST_BRANCH, content, new ArrayList<ChatReply.Row>(),
                ChatLink.BRANCH_MAP, "Xem bản đồ");
    }

    private ChatReply savingRates() {
        List<InterestRate> rates = data.savingRates();
        if (rates.isEmpty()) {
            return ChatReply.text(ChatIntent.SAVING_RATES, "Hiện chưa có bảng lãi suất tiết kiệm.");
        }
        List<ChatReply.Row> rows = new ArrayList<>();
        for (InterestRate rate : rates) {
            rows.add(new ChatReply.Row(rate.getTermMonths() + " tháng", Percent.format(rate.getAnnualRatePercent())));
        }
        String content = "Lãi suất tiết kiệm hiện hành (theo năm), trả lãi cuối kỳ:";
        for (Account account : data.accounts()) {
            if (account.getType() == AccountType.SAVING) {
                return ChatReply.withLink(ChatIntent.SAVING_RATES, content, rows, ChatLink.SAVING_DETAIL,
                        "Xem sổ tiết kiệm của tôi", account.getNumber());
            }
        }
        return new ChatReply(ChatIntent.SAVING_RATES, content, rows, null, null);
    }

    private ChatReply loan() {
        StringBuilder content = new StringBuilder("Khoản vay do cán bộ lập tại quầy, bạn không tự đăng ký trên app.");
        List<ChatReply.Row> rows = new ArrayList<>();
        String onlyLoan = null;
        for (Account account : data.accounts()) {
            if (account.getType() == AccountType.MORTGAGE) {
                rows.add(new ChatReply.Row(account.getName() + " " + mask(account.getNumber()),
                        Money.format(account.getBalance())));
                onlyLoan = rows.size() == 1 ? account.getNumber() : null;
            }
        }
        if (!rows.isEmpty()) {
            content.append(" Các khoản vay hiện có của bạn:");
            if (onlyLoan != null) {
                return ChatReply.withLink(ChatIntent.LOAN, content.toString(), rows, ChatLink.LOAN_DETAIL,
                        "Xem khoản vay", onlyLoan);
            }
            return ChatReply.withLink(ChatIntent.LOAN, content.toString(), rows, ChatLink.ACCOUNTS, "Xem khoản vay");
        }
        content.append(" Bạn hãy đến chi nhánh gần nhất để được tư vấn.");
        return ChatReply.withLink(ChatIntent.LOAN, content.toString(), rows, ChatLink.BRANCH_MAP, "Tìm chi nhánh");
    }

    /** "•••• 1234": chỉ lộ 4 số cuối. */
    @NonNull
    private static String mask(@NonNull String number) {
        String tail = number.length() <= 4 ? number : number.substring(number.length() - 4);
        return "•••• " + tail;
    }
}
