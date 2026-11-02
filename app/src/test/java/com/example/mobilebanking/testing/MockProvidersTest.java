package com.example.mobilebanking.testing;

import com.example.mobilebanking.data.service.MockBillProvider;
import com.example.mobilebanking.data.service.MockCatalogProvider;
import com.example.mobilebanking.data.service.MockEcommerceProvider;
import com.example.mobilebanking.data.service.MockTopupProvider;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.mobilebanking.domain.model.service.CatalogItem;
import com.example.mobilebanking.domain.model.service.Order;
import com.example.mobilebanking.domain.model.service.OrderStatus;
import com.example.mobilebanking.domain.model.service.Quote;
import com.example.mobilebanking.domain.model.banking.Receipt;
import com.example.mobilebanking.domain.model.service.ServiceType;
import com.example.mobilebanking.domain.model.service.UtilityRequest;
import com.example.mobilebanking.domain.model.service.ProviderException;
import com.example.mobilebanking.domain.rules.service.TicketCodeGenerator;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class MockProvidersTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-17T03:00:00Z"), ZoneOffset.UTC);

    private static UtilityRequest bill(ServiceType type, String code) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.CUSTOMER_CODE, code);
        return new UtilityRequest(type, params);
    }

    private static UtilityRequest topup(String carrier, String phone, String denomination) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.CARRIER, carrier);
        params.put(UtilityRequest.PHONE, phone);
        params.put(UtilityRequest.DENOMINATION, denomination);
        return new UtilityRequest(ServiceType.PHONE_TOPUP, params);
    }

    private static UtilityRequest item(ServiceType type, String id, int qty) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, id);
        params.put(UtilityRequest.QTY, Integer.toString(qty));
        return new UtilityRequest(type, params);
    }

    private static Order orderOf(Quote quote, String id) {
        return new Order(id, quote.getServiceType(), quote.getProviderId(), "cus-1", quote.getPayload(),
                quote.getAmount(), "txn-" + id, OrderStatus.PENDING, null, CLOCK.instant());
    }

    private static ProviderException.Reason reasonOf(Runnable action) {
        try {
            action.run();
        } catch (ProviderException e) {
            return e.getReason();
        }
        fail("Phải bị nhà cung cấp từ chối");
        return null;
    }

    // ---- Hóa đơn điện, nước ----

    @Test
    public void bill_lookupReturnsCustomerPeriodDueDateAndAmountMatchingFigma() {
        Quote quote = new MockBillProvider().lookup(bill(ServiceType.ELECTRICITY, "PE0123456789"));
        assertEquals(842_000L, quote.getAmount());
        assertEquals("Điện lực TP.HCM (EVN)", quote.getTitle());
        assertEquals("Phạm Ngọc Anh", quote.getPayload().get("customerName"));
        assertEquals("09/2026", quote.getPayload().get("period"));
        assertEquals("2026-10-20", quote.getPayload().get("dueDate"));
        assertEquals("Tiền điện EVN", quote.getPayload().get(Quote.DESCRIPTION));
    }

    @Test
    public void bill_codeIsNormalized() {
        Quote quote = new MockBillProvider().lookup(bill(ServiceType.ELECTRICITY, " pe0123 456 789 "));
        assertEquals(842_000L, quote.getAmount());
    }

    @Test
    public void bill_unknownCodeIsNotFound() {
        MockBillProvider provider = new MockBillProvider();
        assertEquals(ProviderException.Reason.NOT_FOUND,
                reasonOf(() -> provider.lookup(bill(ServiceType.ELECTRICITY, "PE9999999999"))));
    }

    @Test
    public void bill_badFormatIsInvalid() {
        MockBillProvider provider = new MockBillProvider();
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(bill(ServiceType.ELECTRICITY, "12"))));
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(bill(ServiceType.ELECTRICITY, ""))));
    }

    @Test
    public void bill_waterCodeIsNotFoundAsElectricity() {
        MockBillProvider provider = new MockBillProvider();
        assertEquals(215_000L, provider.lookup(bill(ServiceType.WATER, "WA0123456789")).getAmount());
        assertEquals(ProviderException.Reason.NOT_FOUND,
                reasonOf(() -> provider.lookup(bill(ServiceType.ELECTRICITY, "WA0123456789"))));
    }

    @Test
    public void bill_afterFulfillLookupReportsAlreadyPaid() {
        MockBillProvider provider = new MockBillProvider();
        Quote quote = provider.lookup(bill(ServiceType.ELECTRICITY, "PE0123456789"));
        Receipt receipt = provider.fulfill(orderOf(quote, "o1"));
        assertNull(receipt.getCode());
        assertEquals(ProviderException.Reason.ALREADY_PAID,
                reasonOf(() -> provider.lookup(bill(ServiceType.ELECTRICITY, "PE0123456789"))));
        assertEquals(ProviderException.Reason.ALREADY_PAID, reasonOf(() -> provider.fulfill(orderOf(quote, "o2"))));
    }

    // ---- Nạp điện thoại ----

    @Test
    public void topup_quoteIsDenominationMinusDiscount() {
        Quote quote = new MockTopupProvider().lookup(topup("VIETTEL", "0901 234 567", "100000"));
        assertEquals(100_000L, quote.getAmount());
        assertEquals("0901234567", quote.getPayload().get(UtilityRequest.PHONE));
        assertEquals("Nạp tiền Viettel 0901234567", quote.getPayload().get(Quote.DESCRIPTION));
        assertEquals("0", quote.getPayload().get("discount"));
    }

    @Test
    public void topup_rejectsBadPhoneCarrierAndDenomination() {
        MockTopupProvider provider = new MockTopupProvider();
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(topup("VIETTEL", "123", "100000"))));
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(topup("VIETTEL", "1901234567", "100000"))));
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(topup("UNKNOWN", "0901234567", "100000"))));
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(topup("VIETTEL", "0901234567", "15000"))));
    }

    @Test
    public void topup_offersFigmaCarriersAndDenominations() {
        MockTopupProvider provider = new MockTopupProvider();
        assertEquals(3, provider.carriers().size());
        assertEquals(6, provider.denominations().size());
        assertEquals(Long.valueOf(10_000L), provider.denominations().get(0));
        assertEquals(Long.valueOf(500_000L), provider.denominations().get(5));
    }

    // ---- Danh mục: vé máy bay, suất chiếu, khách sạn, sản phẩm ----

    @Test
    public void catalog_hasFigmaDataForEveryCategory() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        List<CatalogItem> flights = provider.getItems(ServiceType.FLIGHT);
        assertEquals(180, flights.size()); // 6 chuyến (3 đi, 3 về) x 30 ngày
        assertEquals(1_450_000L, flights.get(0).getUnitPrice());
        assertEquals("06:00", flights.get(0).detail(CatalogItem.DEPART));
        assertEquals("VN123", flights.get(0).detail(CatalogItem.FLIGHT_NO));
        assertEquals("2026-10-18", flights.get(0).detail(CatalogItem.DATE));
        assertEquals(81, provider.getItems(ServiceType.MOVIE).size()); // 3 phim x 3 ngày x 3 rạp x 3 suất
        List<CatalogItem> hotels = provider.getItems(ServiceType.HOTEL);
        assertEquals(4, hotels.size());
        assertEquals(1_350_000L, hotels.get(0).getUnitPrice());
        assertTrue(provider.getItems(ServiceType.ECOMMERCE).isEmpty()); // đơn hàng tra theo mã, không có danh mục
        assertTrue(provider.getItems(ServiceType.WATER).isEmpty());
    }

    @Test
    public void catalog_lookupPricesByQuantityAndChecksStock() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        Quote quote = provider.lookup(item(ServiceType.HOTEL, "HT-MUONGTHANH", 2));
        assertEquals(2_700_000L, quote.getAmount());
        assertEquals(ProviderException.Reason.OUT_OF_STOCK,
                reasonOf(() -> provider.lookup(item(ServiceType.HOTEL, "HT-NOVOTEL", 4))));
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(item(ServiceType.HOTEL, "HT-MUONGTHANH", 0))));
        assertEquals(ProviderException.Reason.NOT_FOUND,
                reasonOf(() -> provider.lookup(item(ServiceType.HOTEL, "HT-NONE", 1))));
        // Sai loại: mã khách sạn không phải vé máy bay
        assertEquals(ProviderException.Reason.NOT_FOUND,
                reasonOf(() -> provider.lookup(item(ServiceType.FLIGHT, "HT-MUONGTHANH", 1))));
    }

    @Test
    public void catalog_fulfillDecrementsStockAndIssuesTicketCode() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        Quote quote = provider.lookup(item(ServiceType.HOTEL, "HT-SILKPATH", 1));
        Receipt receipt = provider.fulfill(orderOf(quote, "o1"));
        assertNotNull(receipt.getCode());
        assertTrue(receipt.getCode().startsWith("HT-"));
        assertEquals(3, provider.getItems(ServiceType.HOTEL).get(1).getStock());
    }

    @Test
    public void catalog_fulfillRejectsWhenStockRunOutBetweenQuoteAndFulfill() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        Quote first = provider.lookup(item(ServiceType.HOTEL, "HT-NOVOTEL", 2));
        Quote second = provider.lookup(item(ServiceType.HOTEL, "HT-NOVOTEL", 2));
        provider.fulfill(orderOf(first, "o1"));
        assertEquals(ProviderException.Reason.OUT_OF_STOCK, reasonOf(() -> provider.fulfill(orderOf(second, "o2"))));
        assertEquals(1, provider.getItems(ServiceType.HOTEL).get(2).getStock());
    }

    private static List<String> firstFreeSeats(MockCatalogProvider provider, String id, int count) {
        java.util.Set<String> taken = provider.getTakenSeats(id);
        List<String> free = new java.util.ArrayList<>();
        for (String seat : MockCatalogProvider.allSeats()) {
            if (!taken.contains(seat) && free.size() < count) {
                free.add(seat);
            }
        }
        return free;
    }

    @Test
    public void catalog_movieAutoAssignsFirstFreeSeats() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        String id = provider.getItems(ServiceType.MOVIE).get(0).getId();
        List<String> expected = firstFreeSeats(provider, id, 2);
        Quote quote = provider.lookup(item(ServiceType.MOVIE, id, 2));
        assertEquals(190_000L, quote.getAmount());
        Receipt receipt = provider.fulfill(orderOf(quote, "o1"));
        assertEquals(String.join(", ", expected), receipt.getDetails().get("seats"));
        assertTrue(receipt.getCode().startsWith("MV-"));
        // Hai vé kế tiếp lấy hai ghế trống kế tiếp, không trùng ghế đã giữ
        List<String> next = firstFreeSeats(provider, id, 2);
        Receipt second = provider.fulfill(orderOf(provider.lookup(item(ServiceType.MOVIE, id, 2)), "o2"));
        assertEquals(String.join(", ", next), second.getDetails().get("seats"));
        assertFalse(expected.removeAll(next));
    }

    @Test
    public void catalog_movieExplicitSeatsAreReservedAndCannotBeTakenTwice() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        String id = provider.getItems(ServiceType.MOVIE).get(0).getId();
        List<String> free = firstFreeSeats(provider, id, 2);
        java.util.Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, id);
        params.put(UtilityRequest.SEATS, String.join(",", free));
        UtilityRequest request = new UtilityRequest(ServiceType.MOVIE, params);
        Quote quote = provider.lookup(request);
        assertEquals(190_000L, quote.getAmount());
        assertEquals(String.join(", ", free), quote.getPayload().get(UtilityRequest.SEATS));
        Receipt receipt = provider.fulfill(orderOf(quote, "o1"));
        assertEquals(String.join(", ", free), receipt.getDetails().get("seats"));
        assertTrue(provider.getTakenSeats(id).containsAll(free));
        assertEquals(ProviderException.Reason.OUT_OF_STOCK, reasonOf(() -> provider.lookup(request)));
        // Ghế không có trên sơ đồ
        java.util.Map<String, String> bad = new HashMap<>(params);
        bad.put(UtilityRequest.SEATS, "Z9");
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(new UtilityRequest(ServiceType.MOVIE, bad))));
    }

    @Test
    public void catalog_prefixesByCategory() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        assertTrue(provider.fulfill(orderOf(provider.lookup(
                item(ServiceType.FLIGHT, provider.getItems(ServiceType.FLIGHT).get(0).getId(), 1)), "f")).getCode().startsWith("FL-"));
        assertTrue(provider.fulfill(orderOf(provider.lookup(
                item(ServiceType.HOTEL, "HT-MUONGTHANH", 1)), "h")).getCode().startsWith("HT-"));
    }

    @Test
    public void catalog_ticketCodesNeverRepeat() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(5));
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            Quote quote = provider.lookup(item(ServiceType.MOVIE, provider.getItems(ServiceType.MOVIE).get(0).getId(), 1));
            assertTrue(codes.add(provider.fulfill(orderOf(quote, "o" + i)).getCode()));
        }
        assertEquals(codes, provider.issuedCodes());
    }

    @Test
    public void ticketCodeGenerator_retriesOnCollisionAndFailsWhenExhausted() {
        String first = TicketCodeGenerator.generate("FL", new Random(1), c -> false);
        String second = TicketCodeGenerator.generate("FL", new Random(1), c -> c.equals(first));
        assertFalse(first.equals(second));
        assertTrue(first.matches("FL-[A-Z2-9]{6}"));
        try {
            TicketCodeGenerator.generate("FL", new Random(1), c -> true);
            fail("Phải báo hết lượt thử");
        } catch (IllegalStateException expected) {
            // đúng
        }
    }

    @Test
    public void catalog_flightDatesStartTomorrowRelativeToClock() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        LocalDate first = LocalDate.parse(provider.getItems(ServiceType.FLIGHT).get(0).detail(CatalogItem.DATE));
        assertEquals(LocalDate.of(2026, 10, 18), first);
    }

    // ---- Đơn hàng sàn thương mại điện tử ----

    private static UtilityRequest order(String platform, String code) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.PLATFORM, platform);
        params.put(UtilityRequest.ORDER_CODE, code);
        return new UtilityRequest(ServiceType.ECOMMERCE, params);
    }

    @Test
    public void ecommerce_lookupReturnsSellerAndFixedAmount() {
        MockEcommerceProvider provider = new MockEcommerceProvider();
        Quote quote = provider.lookup(order(MockEcommerceProvider.SHOPEE, " spx2610 278841 "));
        assertEquals(590_000L, quote.getAmount());
        assertEquals("ABC Store", quote.getPayload().get("seller"));
        assertEquals("Shopee", quote.getPayload().get("platformName"));
    }

    @Test
    public void ecommerce_wrongPlatformOrUnknownCodeIsNotFound() {
        MockEcommerceProvider provider = new MockEcommerceProvider();
        assertEquals(ProviderException.Reason.NOT_FOUND,
                reasonOf(() -> provider.lookup(order(MockEcommerceProvider.LAZADA, "SPX2610278841"))));
        assertEquals(ProviderException.Reason.NOT_FOUND,
                reasonOf(() -> provider.lookup(order(MockEcommerceProvider.SHOPEE, "SPX0000000000"))));
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(order(MockEcommerceProvider.SHOPEE, "SPX1"))));
    }

    @Test
    public void ecommerce_eachOrderPaysOnlyOnce() {
        MockEcommerceProvider provider = new MockEcommerceProvider();
        Quote quote = provider.lookup(order(MockEcommerceProvider.TIKI, "TKI7700112233"));
        provider.fulfill(orderOf(quote, "o1"));
        assertEquals(ProviderException.Reason.ALREADY_PAID,
                reasonOf(() -> provider.lookup(order(MockEcommerceProvider.TIKI, "TKI7700112233"))));
    }

    @Test
    public void hotel_priceMultipliesByRoomsAndNightsButStockCountsRooms() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        java.util.Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, "HT-MUONGTHANH");
        params.put(UtilityRequest.ROOMS, "2");
        params.put(UtilityRequest.NIGHTS, "3");
        params.put(UtilityRequest.CHECK_IN, "2026-10-28");
        Quote quote = provider.lookup(new UtilityRequest(ServiceType.HOTEL, params));
        assertEquals(1_350_000L * 2 * 3, quote.getAmount());
        assertEquals("3", quote.getPayload().get(UtilityRequest.NIGHTS));
        provider.fulfill(orderOf(quote, "o1"));
        assertEquals(4, provider.getItems(ServiceType.HOTEL).get(0).getStock()); // 6 phòng - 2 phòng
        params.put(UtilityRequest.NIGHTS, "0");
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(new UtilityRequest(ServiceType.HOTEL, params))));
    }

    @Test
    public void flight_roundTripSumsBothLegsAndDeductsBothSeats() {
        MockCatalogProvider provider = new MockCatalogProvider(CLOCK, new Random(1));
        List<CatalogItem> flights = provider.getItems(ServiceType.FLIGHT);
        CatalogItem out = flights.get(0);
        CatalogItem back = null;
        for (CatalogItem f : flights) {
            if (f.detail(CatalogItem.FLIGHT_NO).equals("VJ458")
                    && f.detail(CatalogItem.DATE).compareTo(out.detail(CatalogItem.DATE)) > 0) {
                back = f;
                break;
            }
        }
        java.util.Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, out.getId());
        params.put(UtilityRequest.RETURN_ITEM_ID, back.getId());
        Quote quote = provider.lookup(new UtilityRequest(ServiceType.FLIGHT, params));
        assertEquals(1_450_000L + 1_090_000L, quote.getAmount());
        provider.fulfill(orderOf(quote, "o1"));
        assertEquals(19, provider.getItems(ServiceType.FLIGHT).get(0).getStock());
        // Chiều về phải ngược tuyến: dùng cùng một chiều thì bị từ chối
        params.put(UtilityRequest.RETURN_ITEM_ID, out.getId());
        assertEquals(ProviderException.Reason.INVALID_REQUEST,
                reasonOf(() -> provider.lookup(new UtilityRequest(ServiceType.FLIGHT, params))));
    }
}
