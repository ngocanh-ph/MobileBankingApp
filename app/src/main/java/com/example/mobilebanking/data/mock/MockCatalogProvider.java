package com.example.mobilebanking.data.mock;

import androidx.annotation.NonNull;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.domain.model.transaction.Quote;
import com.example.mobilebanking.domain.model.transaction.Receipt;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.Order;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;
import com.example.mobilebanking.domain.port.ProviderException;
import com.example.mobilebanking.domain.port.UtilityProvider;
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

    public static final String SEAT_ROWS = "ABCDEF";
    public static final int SEAT_COLUMNS = 8;
    public static final int MOVIE_CAPACITY = SEAT_ROWS.length() * SEAT_COLUMNS;
    public static final String CINEMA = "Rạp MAV Cinema · Quận 7";

    private static final DateTimeFormatter COMPACT = DateTimeFormatter.BASIC_ISO_DATE;
    private static final int MAX_QTY = 9;
    private static final int MAX_NIGHTS = 30;
    private static final int FLIGHT_DAYS = 30;

    private final Random random;
    private final Map<String, CatalogItem> items = new LinkedHashMap<>();
    private final Set<String> usedCodes = new HashSet<>();
    private final Map<String, Receipt> fulfilled = new HashMap<>();
    /** Ghế đã bán hoặc đã giữ theo từng suất chiếu. */
    private final Map<String, Set<String>> takenSeats = new HashMap<>();

    public MockCatalogProvider(@NonNull Clock clock, @NonNull Random random) {
        this.random = random;
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        seedFlights(today);
        seedMovies(today);
        seedHotels();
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
        // {số hiệu, hãng, đi, đến, giá, hạng chỗ, chiều} chiều: 0 = SGN-HAN, 1 = HAN-SGN
        String[][] flights = {
                {"VN123", "Vietnam Airlines", "06:00", "08:10", "1450000", "20", "0"},
                {"VJ456", "Vietjet Air", "09:30", "11:40", "1120000", "12", "0"},
                {"VN125", "Vietnam Airlines", "14:20", "16:30", "1380000", "8", "0"},
                {"VN124", "Vietnam Airlines", "07:30", "09:40", "1420000", "20", "1"},
                {"VJ458", "Vietjet Air", "19:30", "21:40", "1090000", "12", "1"},
                {"VN126", "Vietnam Airlines", "16:50", "19:00", "1360000", "8", "1"}};
        for (int day = 1; day <= FLIGHT_DAYS; day++) {
            LocalDate date = today.plusDays(day);
            for (int i = 0; i < flights.length; i++) {
                String[] f = flights[i];
                boolean back = "1".equals(f[6]);
                String from = back ? "HAN" : "SGN";
                String to = back ? "SGN" : "HAN";
                add(new CatalogItem("FL-" + f[0] + "-" + COMPACT.format(date), ServiceType.FLIGHT,
                        f[1].startsWith("Vietjet") ? "VIETJET" : "VNA", f[1], from + " - " + to,
                        Long.parseLong(f[4]), Integer.parseInt(f[5]), i,
                        map(CatalogItem.DATE, date.toString(), CatalogItem.DEPART, f[2], CatalogItem.ARRIVE, f[3],
                                CatalogItem.DURATION, "2g 10p", CatalogItem.ROUTE, from + " - " + to,
                                CatalogItem.FLIGHT_NO, f[0], CatalogItem.FROM, from, CatalogItem.TO, to,
                                CatalogItem.BADGE, "Bay thẳng")));
            }
        }
    }

    private void seedMovies(LocalDate today) {
        String[] times = {"18:30", "20:15", "22:00"};
        int movieIndex = 0;
        for (com.example.mobilebanking.domain.model.utility.MovieInfo movie : MockMovies.MOVIES) {
            if (movie.isNowShowing()) {
                for (int day = 0; day <= 2; day++) {
                    LocalDate date = today.plusDays(day);
                    for (int c = 0; c < MockMovies.CINEMAS.length; c++) {
                        String[] cinema = MockMovies.CINEMAS[c];
                        for (int t = 0; t < times.length; t++) {
                            String id = "MV-" + movie.getId() + "-" + cinema[0] + "-" + times[t].replace(":", "") + "-"
                                    + COMPACT.format(date);
                            int sold = (movieIndex * 7 + c * 5 + t * 11 + day * 3) % 30 + 6;
                            Set<String> taken = new LinkedHashSet<>(pickSeats(id, sold));
                            takenSeats.put(id, taken);
                            add(new CatalogItem(id, ServiceType.MOVIE, "MAVCINEMA", movie.getTitle(),
                                    movie.getGenre() + " · " + movie.getMinutes() + " phút · " + movie.getRating(),
                                    95_000L, MOVIE_CAPACITY - taken.size(), movieIndex,
                                    map(CatalogItem.DATE, date.toString(), CatalogItem.TIME, times[t],
                                            CatalogItem.MOVIE_ID, movie.getId(), CatalogItem.CINEMA, cinema[1],
                                            CatalogItem.CINEMA_AREA, cinema[2])));
                        }
                    }
                }
            }
            movieIndex++;
        }
    }

    /** Nhãn mọi ghế theo thứ tự hàng rồi cột: A1..A8, B1..B8... */
    @NonNull
    public static List<String> allSeats() {
        List<String> seats = new ArrayList<>();
        for (int r = 0; r < SEAT_ROWS.length(); r++) {
            for (int c = 1; c <= SEAT_COLUMNS; c++) {
                seats.add(SEAT_ROWS.charAt(r) + Integer.toString(c));
            }
        }
        return seats;
    }

    /** Chọn {@code count} ghế đã bán ban đầu, rải rác nhưng cố định theo mã suất chiếu. */
    @NonNull
    private static List<String> pickSeats(@NonNull String itemId, int count) {
        List<String> seats = allSeats();
        Collections.shuffle(seats, new Random(itemId.hashCode()));
        return seats.subList(0, count);
    }

    private void seedHotels() {
        add(new CatalogItem("HT-MUONGTHANH", ServiceType.HOTEL, "MUONGTHANH", "Mường Thanh Luxury", "Mỹ Khê, Đà Nẵng",
                1_350_000L, 6, 0, map(CatalogItem.AREA, "Đà Nẵng", CatalogItem.RATING, "8,8")));
        add(new CatalogItem("HT-SILKPATH", ServiceType.HOTEL, "SILKPATH", "Silk Path Boutique",
                "Hoàn Kiếm, Hà Nội", 2_126_900L, 4, 1, map(CatalogItem.AREA, "Hà Nội", CatalogItem.RATING, "9")));
        add(new CatalogItem("HT-NOVOTEL", ServiceType.HOTEL, "NOVOTEL", "Novotel Danang", "Sông Hàn, Đà Nẵng",
                2_200_000L, 3, 2, map(CatalogItem.AREA, "Đà Nẵng", CatalogItem.RATING, "8,7")));
        add(new CatalogItem("HT-MINERVA", ServiceType.HOTEL, "MINERVA", "Minerva Church Hotel",
                "Nhà Thờ, Hoàn Kiếm", 1_719_800L, 5, 3, map(CatalogItem.AREA, "Hà Nội", CatalogItem.RATING, "8,6")));
        add(new CatalogItem("HT-SAIGONGRAND", ServiceType.HOTEL, "SAIGONGRAND", "Saigon Grand Palace",
                "Quận 1, TP. Hồ Chí Minh", 2_850_000L, 4, 4,
                map(CatalogItem.AREA, "TP. Hồ Chí Minh", CatalogItem.RATING, "9")));
        add(new CatalogItem("HT-OCEANBAY", ServiceType.HOTEL, "OCEANBAY", "Ocean Bay Resort", "Bãi Dài, Nha Trang",
                1_850_000L, 6, 5, map(CatalogItem.AREA, "Nha Trang", CatalogItem.RATING, "8,5")));
        add(new CatalogItem("HT-STARLIGHT", ServiceType.HOTEL, "STARLIGHT", "Starlight Pine Hotel",
                "Phường 1, Đà Lạt", 950_000L, 5, 6, map(CatalogItem.AREA, "Đà Lạt", CatalogItem.RATING, "8,8")));
        add(new CatalogItem("HT-PEARLLAGOON", ServiceType.HOTEL, "PEARLLAGOON", "Pearl Lagoon Resort",
                "Bãi Trường, Phú Quốc", 3_200_000L, 3, 7, map(CatalogItem.AREA, "Phú Quốc", CatalogItem.RATING, "9,1")));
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
        List<String> chosenSeats = parseSeats(request.param(UtilityRequest.SEATS));
        if (item.getServiceType() == ServiceType.MOVIE && request.param(UtilityRequest.SEATS) != null) {
            if (chosenSeats.isEmpty() || chosenSeats.size() > MAX_QTY || !allSeats().containsAll(chosenSeats)) {
                throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
            }
            for (String seat : chosenSeats) {
                if (takenSeats.getOrDefault(item.getId(), Collections.emptySet()).contains(seat)) {
                    throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
                }
            }
        }
        CatalogItem back = null;
        String returnId = request.param(UtilityRequest.RETURN_ITEM_ID);
        if (item.getServiceType() == ServiceType.FLIGHT && returnId != null) {
            back = items.get(returnId);
            if (back == null || back.getServiceType() != ServiceType.FLIGHT
                    || !back.detail(CatalogItem.FROM).equals(item.detail(CatalogItem.TO))
                    || !back.detail(CatalogItem.TO).equals(item.detail(CatalogItem.FROM))
                    || back.detail(CatalogItem.DATE).compareTo(item.detail(CatalogItem.DATE)) < 0) {
                throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
            }
            if (back.getStock() < 1) {
                throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
            }
        }
        boolean hotel = item.getServiceType() == ServiceType.HOTEL;
        long qty = chosenSeats.isEmpty() ? request.longParam(UtilityRequest.QTY, 1) : chosenSeats.size();
        if (hotel && request.param(UtilityRequest.ROOMS) != null) {
            qty = request.longParam(UtilityRequest.ROOMS, 1);
        }
        long nights = hotel ? request.longParam(UtilityRequest.NIGHTS, 1) : 1;
        if (qty < 1 || qty > MAX_QTY || nights < 1 || nights > MAX_NIGHTS) {
            throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
        }
        if (qty > item.getStock()) {
            throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
        }
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put(UtilityRequest.ITEM_ID, item.getId());
        payload.put("title", item.getTitle());
        payload.put(UtilityRequest.QTY, Long.toString(qty));
        if (!chosenSeats.isEmpty()) {
            payload.put(UtilityRequest.SEATS, String.join(", ", chosenSeats));
        }
        if (hotel) {
            payload.put(UtilityRequest.NIGHTS, Long.toString(nights));
            String checkIn = request.param(UtilityRequest.CHECK_IN);
            if (checkIn != null) {
                payload.put(UtilityRequest.CHECK_IN, checkIn);
            }
        }
        long extra = 0;
        if (back != null) {
            extra = back.getUnitPrice() * qty;
            payload.put(UtilityRequest.RETURN_ITEM_ID, back.getId());
            payload.put("returnFlightNo", back.detail(CatalogItem.FLIGHT_NO));
            payload.put("returnDate", back.detail(CatalogItem.DATE));
            payload.put("returnDepart", back.detail(CatalogItem.DEPART));
        }
        payload.put("unitPrice", Long.toString(item.getUnitPrice()));
        payload.putAll(item.getDetails());
        payload.put("art", Integer.toString(item.getArt()));
        payload.put(Quote.DESCRIPTION, descriptionOf(item));
        return new Quote(item.getServiceType(), item.getProviderId(), item.getTitle(), item.getSubtitle(),
                Math.multiplyExact(Math.multiplyExact(item.getUnitPrice(), qty), nights) + extra, payload);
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
            Set<String> taken = takenSeats.computeIfAbsent(item.getId(), k -> new LinkedHashSet<>());
            List<String> chosen = parseSeats(order.getPayload().get(UtilityRequest.SEATS));
            if (chosen.isEmpty()) {
                for (String seat : allSeats()) {
                    if (chosen.size() < qty && !taken.contains(seat)) {
                        chosen.add(seat);
                    }
                }
            } else {
                for (String seat : chosen) {
                    if (taken.contains(seat)) {
                        throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
                    }
                }
            }
            if (chosen.size() != qty) {
                throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
            }
            taken.addAll(chosen);
            details.put("seats", String.join(", ", chosen));
        }
        items.put(item.getId(), item.withStock(item.getStock() - qty));
        String returnId = order.getPayload().get(UtilityRequest.RETURN_ITEM_ID);
        if (item.getServiceType() == ServiceType.FLIGHT && returnId != null) {
            CatalogItem back = items.get(returnId);
            if (back == null || back.getStock() < qty) {
                items.put(item.getId(), item);
                throw new ProviderException(ProviderException.Reason.OUT_OF_STOCK);
            }
            items.put(back.getId(), back.withStock(back.getStock() - qty));
        }
        String code = TicketCodeGenerator.generate(prefixOf(item.getServiceType()), random, usedCodes::contains);
        usedCodes.add(code);
        Receipt receipt = new Receipt(code, details);
        fulfilled.put(order.getId(), receipt);
        return receipt;
    }

    /** "E5, E6" hoặc "E5,E6" thành danh sách nhãn ghế; rỗng nếu null hoặc rỗng. */
    @NonNull
    static List<String> parseSeats(String raw) {
        List<String> seats = new ArrayList<>();
        if (raw != null) {
            for (String part : raw.split(",")) {
                String seat = part.trim().toUpperCase(java.util.Locale.ROOT);
                if (!seat.isEmpty() && !seats.contains(seat)) {
                    seats.add(seat);
                }
            }
        }
        return seats;
    }

    @NonNull
    @Override
    public synchronized Set<String> getTakenSeats(@NonNull String itemId) {
        return new LinkedHashSet<>(takenSeats.getOrDefault(itemId, Collections.emptySet()));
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
