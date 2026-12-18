package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.dto.SepayWebhookRequest;
import com.ticketbooking.booking_service.saga.SagaBookingStore;
import com.ticketbooking.booking_service.service.BookingValidationService.ValidatedLine;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named = "EVENTPASS_RUN_CROSS_SERVICE_TEST", matches = "true")
@SpringBootTest(properties = {"eventpass.sepay.api-key=test-key", "eventpass.sepay.account=123456", "eventpass.sepay.bank=VPBank", "eventpass.sepay.recovery-interval-ms=3600000"})
class SepayCrossServiceTests {
	@Autowired SagaBookingStore store;
	@Autowired SepayPaymentService payments;
	@Autowired JdbcTemplate bookingsDb;
	@Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
	@Autowired com.ticketbooking.booking_service.repository.BookingRepository bookingRepository;
	@Autowired com.ticketbooking.booking_service.service.TicketService ticketService;
	@MockitoBean EventInventoryClient inventory;
	private final JdbcTemplate eventsDb = new JdbcTemplate(new DriverManagerDataSource("jdbc:postgresql://localhost:55432/db_event", "postgres", "123456"));
	private final RestTemplate http = new RestTemplate();
	private final UUID event = UUID.randomUUID(), category = UUID.randomUUID(), buyer = UUID.randomUUID(), competingHold = UUID.randomUUID();
	private UUID booking;
	private long transaction;
	private long secondTransaction;
	private final AtomicBoolean loseReply = new AtomicBoolean();

	@BeforeEach void setup() {
		when(inventory.eventState(any())).thenAnswer(invocation -> {
			var headers = new HttpHeaders(); headers.set("X-Inventory-Key", "test-inventory-key-12345678901234567890");
			return http.exchange("http://localhost:8082/api/inventory/events/" + invocation.getArgument(0) + "/state", HttpMethod.GET,
					new HttpEntity<Void>(headers), EventInventoryClient.EventState.class).getBody();
		});
		eventsDb.update("INSERT INTO events(id,title,location,event_date,sales_start_at,sales_end_at,version,max_tickets_per_order,publication_status) VALUES (?, '84 isolated', 'test', '2030-01-01', CURRENT_TIMESTAMP - interval '1 day', CURRENT_TIMESTAMP + interval '1 day', 0, 10, 'PUBLISHED')", event);
		eventsDb.update("INSERT INTO ticket_categories(id,event_id,name,price,total_quantity,available_quantity,version) VALUES (?, ?, 'test', 10000, 1, 1, 0)", category, event);
		booking = store.createPending(buyer, event, new BigDecimal("10000"), List.of(new ValidatedLine(category, 1, new BigDecimal("10000")))).getId();
		var request = request(booking);
		callInventory("reserve", request);
		store.markReserved(booking);
		callInventory("release", request);
		bookingsDb.update("UPDATE bookings SET booking_time=?, reserved_until=?, status='CANCELLED', cancellation_reason='EXPIRED' WHERE id=?", java.sql.Timestamp.from(Instant.now().minusSeconds(600)), java.sql.Timestamp.from(Instant.now().minusSeconds(60)), booking);
		transaction = Math.abs(UUID.randomUUID().getMostSignificantBits() % 1000000000000L) + 1;
		secondTransaction = transaction + 1000000000000L;
		doAnswer(invocation -> {
			try { callInventory("reserve", invocation.getArgument(0)); }
			catch (org.springframework.web.client.HttpClientErrorException.BadRequest ex) { throw new com.ticketbooking.booking_service.exception.InvalidBookingRequestException("insufficient"); }
			if (loseReply.getAndSet(false)) throw new RuntimeException("simulated lost HTTP response after Event commit");
			return null;
		}).when(inventory).reserve(any());
	}

	@AfterEach void clean() {
		bookingsDb.update("DELETE FROM reconciliation_actions WHERE provider_id=?", transaction);
		bookingsDb.update("DELETE FROM sepay_transactions WHERE provider_id=?", transaction);
		bookingsDb.update("DELETE FROM sepay_transactions WHERE provider_id=?", secondTransaction);
		bookingsDb.update("DELETE FROM booking_items WHERE booking_id=?", booking);
		bookingsDb.update("DELETE FROM bookings WHERE id=?", booking);
		UUID recovery = UUID.nameUUIDFromBytes(("eventpass-late-payment:" + booking).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		eventsDb.update("DELETE FROM inventory_reservations WHERE booking_id IN (?, ?, ?)", booking, competingHold, recovery);
		eventsDb.update("DELETE FROM ticket_categories WHERE id=?", category);
		eventsDb.update("DELETE FROM events WHERE id=?", event);
	}

	@Test void recoversWithoutProviderRetryAfterEventCommittedAndReplyWasLost() {
		loseReply.set(true);
		assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> payments.receive(payload()));
		assertEquals("PENDING", outcome());
		assertEquals(0, available());
		// A new service instance has no in-memory knowledge of the first attempt.
		var restarted = new SepayPaymentService(bookingsDb, bookingRepository, inventory, "test-key", "123456", "VPBank", false, transactionManager, ticketService);
		restarted.recoverPending();
		assertEquals("MATCHED", outcome());
		assertEquals("CONFIRMED", state());
		assertEquals(1, bookingsDb.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, booking));
		assertEquals(0, available());
		callInventory("release", request(booking));
		assertEquals(0, available());
	}

	@Test void cancelledEventRoutesLaterPaymentToReviewOverRealEventHttp() {
		eventsDb.update("UPDATE events SET publication_status='CANCELLED', cancelled_at=CURRENT_TIMESTAMP-interval '10 seconds' WHERE id=?", event);
		bookingsDb.update("UPDATE bookings SET status='RESERVED', reserved_until=CURRENT_TIMESTAMP+interval '3 minutes' WHERE id=?", booking);
		String time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(Instant.now());
		payments.receive(new SepayWebhookRequest(transaction, "VPBank", time, "123456", null, SepayPaymentService.reference(booking), "in", new BigDecimal("10000"), "test"));
		assertEquals("REVIEW", outcome());
		assertEquals("EVENT_CANCELLED", bookingsDb.queryForObject("SELECT reason FROM sepay_transactions WHERE provider_id=?", String.class, transaction));
		assertEquals(0, bookingsDb.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, booking));
	}

	@RepeatedTest(5) void latePaymentCompetesForLastTicketWithoutOverselling() throws Exception {
		var start = new CountDownLatch(1);
		var pool = Executors.newFixedThreadPool(2);
		try {
			var payment = pool.submit(() -> { start.await(); payments.receive(payload()); return null; });
			var competitor = pool.submit(() -> { start.await(); try { callInventory("reserve", request(competingHold)); return true; } catch (org.springframework.web.client.HttpClientErrorException.BadRequest ex) { return false; } });
			start.countDown(); payment.get(30, TimeUnit.SECONDS);
			boolean otherWon = competitor.get(30, TimeUnit.SECONDS);
			assertEquals(0, available());
			assertEquals(otherWon ? "REVIEW" : "MATCHED", outcome());
			assertEquals(otherWon ? "CANCELLED" : "CONFIRMED", state());
			assertEquals(otherWon ? 0 : 1, bookingsDb.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, booking));
		} finally { pool.shutdownNow(); }
	}

	@RepeatedTest(5) void distinctPaymentsCannotConfirmOrReserveTheSameOrderTwice() throws Exception {
		var start = new CountDownLatch(1);
		var pool = Executors.newFixedThreadPool(2);
		try {
			var first = pool.submit(() -> { start.await(); payments.receive(payload(transaction)); return null; });
			var second = pool.submit(() -> { start.await(); payments.receive(payload(secondTransaction)); return null; });
			start.countDown(); first.get(30, TimeUnit.SECONDS); second.get(30, TimeUnit.SECONDS);
			assertEquals("CONFIRMED", state());
			assertEquals(0, available());
			assertEquals(1, bookingsDb.queryForObject("SELECT count(*) FROM sepay_transactions WHERE provider_id IN (?, ?) AND outcome='MATCHED'", Integer.class, transaction, secondTransaction));
			assertEquals(1, bookingsDb.queryForObject("SELECT count(*) FROM sepay_transactions WHERE provider_id IN (?, ?) AND outcome='REVIEW'", Integer.class, transaction, secondTransaction));
			assertEquals(1, bookingsDb.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, booking));
		} finally { pool.shutdownNow(); }
	}

	private com.ticketbooking.booking_service.client.dto.InventoryRequest request(UUID id) {
		var r = new com.ticketbooking.booking_service.client.dto.InventoryRequest();
		r.setBookingId(id); r.setItems(List.of(new com.ticketbooking.booking_service.client.dto.InventoryItemDto(category, 1))); return r;
	}
	private void callInventory(String operation, Object request) {
		var headers = new HttpHeaders(); headers.set("X-Inventory-Key", "test-inventory-key-12345678901234567890");
		http.postForEntity("http://localhost:8082/api/inventory/" + operation, new HttpEntity<>(request, headers), Void.class);
	}
	private SepayWebhookRequest payload() { return payload(transaction); }
	private SepayWebhookRequest payload(long id) {
		String time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(Instant.now().minusSeconds(120));
		return new SepayWebhookRequest(id, "VPBank", time, "123456", null, SepayPaymentService.reference(booking), "in", new BigDecimal("10000"), "test");
	}
	private int available() { return eventsDb.queryForObject("SELECT available_quantity FROM ticket_categories WHERE id=?", Integer.class, category); }
	private String outcome() { return bookingsDb.queryForObject("SELECT outcome FROM sepay_transactions WHERE provider_id=?", String.class, transaction); }
	private String state() { return bookingsDb.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, booking); }
}
