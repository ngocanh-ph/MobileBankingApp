package com.example.mobilebanking.data;

import androidx.annotation.NonNull;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.domain.model.CatalogItem;
import com.example.mobilebanking.domain.model.Order;
import com.example.mobilebanking.domain.model.Quote;
import com.example.mobilebanking.domain.model.Receipt;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.provider.ProviderException;
import com.example.mobilebanking.domain.provider.UtilityProvider;
import com.example.mobilebanking.domain.repository.CatalogRepository;
import com.example.mobilebanking.domain.rules.TicketCodeGenerator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Nhà cung cấp danh mục mock (catalog, Security and Data Model B6): vé máy bay SGN - HAN, suất chiếu, khách sạn Đà
 * Nẵng và sản phẩm, khớp Figma. Mỗi mục có giá và tồn kho; {@link #fulfill} trừ tồn kho (không đủ thì
 * {@code OUT_OF_STOCK}) và sinh mã vé hoặc mã đơn duy nhất. Ngày bay và ngày chiếu tính từ "hôm nay" theo Clock.
 * Ghế phim xếp liên tiếp theo số ghế đã bán: suất 19:30 đã bán 34 nên 2 vé kế tiếp là D5, D6 như Figma.
 */
public class MockCatalogProvider implements UtilityProvider, CatalogRepository {

    public static final int MOVIE_CAPACITY = 60;
    public static final String CINEMA = "Rạp MAV Cinema · Quận 7";

    private static final DateTimeFormatter COMPACT = DateTimeFormatter.BASIC_ISO_DATE;
    private static final int MAX_QTY = 9;

    private final Random random;
    private final Map<String, CatalogItem> items = new LinkedHashMap<>();
    private final Set<String> usedCodes = new HashSet<>();
    private final Map<String, Receipt> fulfilled = new HashMap<>();

    public MockCatalogProvider(@NonNull Clock clock, @NonNull Random random) {
        this.random = random;
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        seedFlights(today);
        seedMovies(today);
        seedHotels();
        seedProducts();
    }

    private void add(CatalogItem item) {
        items.put(item.getId(), item);
    }

    private static Map<String, String> map(String... keyValues) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            result.put(keyValues[i], keyValues[i + 1]);
        }
        return result;
    }

    private void seedFlights(LocalDate today) {
        String[][] flights = {
                {"MAVAIR", "MAV Air", "08:30", "10:35", "1250000", "Bay thẳng", "20"},
                {"SKYVN", "Sky Vietnam", "12:10", "14:15", "1480000", "Bay thẳng", "12"},
                {"LOTUS", "Lotus Air", "19:45", "21:50", "1090000", "Giá tốt", "6"}};
        for (int day = 1; day <= 2; day++) {
            LocalDate date = today.plusDays(day);
            for (int i = 0; i < flights.length; i++) {
                String[] f = flights[i];
                add(new CatalogItem("FL-" + f[0] + "-" + f[2].replace(":", "") + "-" + COMPACT.format(date),
                        ServiceType.FLIGHT, f[0], f[1], "SGN - HAN", Long.parseLong(f[4]), Integer.parseInt(f[6]), i,
                        map(CatalogItem.DATE, date.toString(), CatalogItem.DEPART, f[2], CatalogItem.ARRIVE, f[3],
                                CatalogItem.DURATION, "2g 05p", CatalogItem.ROUTE, "SGN - HAN",
                                CatalogItem.BADGE, f[5])));
            }
        }
    }

    private void seedMovies(LocalDate today) {
        String[][] movies = {
                {"hanh-trinh-sao", "Hành trình sao", "Khoa học viễn tưởng · 2D · 112 phút"},
                {"mua-dem", "Mưa đêm", "Tâm lý · 2D · 98 phút"},
                {"nang-ha", "Nắng hạ", "Tình cảm · 2D · 105 phút"}};
        int[] movieArt = {6, 7, 2};
        String[] times = {"17:30", "19:30", "21:15"};
        int[] sold = {10, 34, 22};
        for (int day = 1; day <= 3; day++) {
            LocalDate date = today.plusDays(day);
            for (int m = 0; m < movies.length; m++) {
                for (int t = 0; t < times.length; t++) {
                    add(new CatalogItem("MV-" + movies[m][0] + "-" + times[t].replace(":", "") + "-"
                            + COMPACT.format(date), ServiceType.MOVIE, "MAVCINEMA", movies[m][1], movies[m][2],
                            95_000L, MOVIE_CAPACITY - sold[t], movieArt[m],
                            map(CatalogItem.DATE, date.toString(), CatalogItem.TIME, times[t],
                                    CatalogItem.MOVIE_ID, movies[m][0], CatalogItem.CINEMA, CINEMA)));
                }
            }
        }
    }

    private void seedHotels() {
        add(new CatalogItem("HT-SUNRISE", ServiceType.HOTEL, "SUNRISE", "Sunrise Bay Hotel", "Mỹ Khê, Đà Nẵng",
                1_350_000L, 6, 3, map(CatalogItem.AREA, "Đà Nẵng", CatalogItem.RATING, "4,7",
                CatalogItem.REVIEWS, "1.2k đánh giá", CatalogItem.TAGS, "popular,sea")));
        add(new CatalogItem("HT-RIVERSIDE", ServiceType.HOTEL, "RIVERSIDE", "Riverside Boutique",
                "Hải Châu, Đà Nẵng", 980_000L, 4, 4, map(CatalogItem.AREA, "Đà Nẵng", CatalogItem.RATING, "4,7",
                CatalogItem.REVIEWS, "1.2k đánh giá", CatalogItem.TAGS, "popular,deal")));
        add(new CatalogItem("HT-OCEANPEARL", ServiceType.HOTEL, "OCEANPEARL", "Ocean Pearl Resort",
                "Sơn Trà, Đà Nẵng", 2_150_000L, 3, 5, map(CatalogItem.AREA, "Đà Nẵng", CatalogItem.RATING, "4,7",
                CatalogItem.REVIEWS, "1.2k đánh giá", CatalogItem.TAGS, "popular,sea")));
    }

    private void seedProducts() {
        add(new CatalogItem("PR-TAINGHE", ServiceType.ECOMMERCE, "MAVSHOP", "Tai nghe không dây", "", 890_000L, 15, 0,
                map(CatalogItem.CATEGORY, "Phụ kiện")));
        add(new CatalogItem("PR-DENBAN", ServiceType.ECOMMERCE, "MAVSHOP", "Đèn bàn LED", "", 350_000L, 25, 2,
                map(CatalogItem.CATEGORY, "Gia dụng")));
        add(new CatalogItem("PR-BINHGIUNHIET", ServiceType.ECOMMERCE, "MAVSHOP", "Bình giữ nhiệt", "", 260_000L, 40, 1,
                map(CatalogItem.CATEGORY, "Gia dụng")));
        add(new CatalogItem("PR-BALO", ServiceType.ECOMMERCE, "MAVSHOP", "Balo laptop", "", 720_000L, 10, 8,
                map(CatalogItem.CATEGORY, "Phụ kiện")));
    }

    @NonNull
    @Override
    public synchronized List<CatalogItem> getItems(@NonNull ServiceType type) {
        List<CatalogItem> result = new ArrayList<>();
        for (CatalogItem item : items.values()) {
            if (item.getServiceType() == type) {
                result.add(item);
            }
        }
        return result;
    }

    @Override
    public boolean supports(@NonNull ServiceType type) {
        return type.isCatalog();
    }

    @NonNull
    @Override
    public synchronized Quote lookup(@NonNull UtilityRequest request) {
        CatalogItem item = items.get(request.param(UtilityRequest.ITEM_ID));
        if (item == null || item.getServiceType() != request.getServiceType()) {
            throw new ProviderException(ProviderException.Reason.NOT_FOUND);
        }
        long qty = request.longParam(UtilityRequest.QTY, 1);
        if (qty < 1 || qty > MAX_QTY) {
            throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
        }
        if (qty > item.getStock()) {
            throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
        }
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put(UtilityRequest.ITEM_ID, item.getId());
        payload.put("title", item.getTitle());
        payload.put(UtilityRequest.QTY, Long.toString(qty));
        payload.put("unitPrice", Long.toString(item.getUnitPrice()));
        payload.putAll(item.getDetails());
        payload.put("art", Integer.toString(item.getArt()));
        payload.put(Quote.DESCRIPTION, descriptionOf(item));
        return new Quote(item.getServiceType(), item.getProviderId(), item.getTitle(), item.getSubtitle(),
                Math.multiplyExact(item.getUnitPrice(), qty), payload);
    }

    @NonNull
    @Override
    public synchronized Receipt fulfill(@NonNull Order order) {
        // Idempotent theo mã đơn: sổ cái Firestore có thể chạy lại khối nguyên tử khi tranh chấp, không được trừ kho hai lần
        Receipt done = fulfilled.get(order.getId());
        if (done != null) {
            return done;
        }
        CatalogItem item = items.get(order.getPayload().get(UtilityRequest.ITEM_ID));
        if (item == null) {
            throw new ProviderException(ProviderException.Reason.NOT_FOUND);
        }
        int qty;
        try {
            qty = Integer.parseInt(order.getPayload().get(UtilityRequest.QTY));
        } catch (NumberFormatException e) {
            throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
        }
        if (qty < 1 || qty > item.getStock()) {
            throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
        }
        Map<String, String> details = new LinkedHashMap<>();
        if (item.getServiceType() == ServiceType.MOVIE) {
            details.put("seats", seatLabels(MOVIE_CAPACITY - item.getStock() + 1, qty));
        }
        items.put(item.getId(), item.withStock(item.getStock() - qty));
        String code = TicketCodeGenerator.generate(prefixOf(item.getServiceType()), random, usedCodes::contains);
        usedCodes.add(code);
        Receipt receipt = new Receipt(code, details);
        fulfilled.put(order.getId(), receipt);
        return receipt;
    }

    /** Nhãn ghế liên tiếp từ ghế số {@code first}: 10 ghế mỗi hàng, ghế 35 là D5. */
    @NonNull
    static String seatLabels(int first, int count) {
        List<String> labels = new ArrayList<>();
        for (int k = first; k < first + count; k++) {
            labels.add(((char) ('A' + (k - 1) / 10)) + Integer.toString((k - 1) % 10 + 1));
        }
        return String.join(", ", labels);
    }

    @NonNull
    private static String prefixOf(@NonNull ServiceType type) {
        switch (type) {
            case FLIGHT:
                return "FL";
            case MOVIE:
                return "MV";
            case HOTEL:
                return "HT";
            default:
                return "OD";
        }
    }

    @NonNull
    private static String descriptionOf(@NonNull CatalogItem item) {
        switch (item.getServiceType()) {
            case FLIGHT:
                return "Vé máy bay " + item.getTitle() + " " + item.detail(CatalogItem.ROUTE);
            case MOVIE:
                return "Vé xem phim " + item.getTitle();
            case HOTEL:
                return "Đặt phòng " + item.getTitle();
            default:
                return "Mua " + item.getTitle();
        }
    }

    /** Mọi mã vé đã phát (kiểm tra không trùng trong test). */
    @NonNull
    public synchronized Set<String> issuedCodes() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(usedCodes));
    }
}
