package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.EventServiceClient;
import com.ticketbooking.booking_service.dto.SepayWebhookRequest;
import com.ticketbooking.booking_service.saga.BookingSagaOrchestrator;
import com.ticketbooking.booking_service.saga.SagaBookingStore;
import com.ticketbooking.booking_service.service.BookingValidationService.ValidatedLine;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import com.ticketbooking.booking_service.service.BookingQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"eventpass.sepay.api-key=test-key", "eventpass.sepay.account=123456", "eventpass.sepay.bank=VPBank"})
class SepayIntegrationTests {
	@Autowired SagaBookingStore store;
	@Autowired BookingSagaOrchestrator saga;
	@Autowired SepayPaymentService payments;
	@Autowired BookingQueryService query;
	@Autowired JdbcTemplate db;
	@Autowired WebApplicationContext context;
	@MockitoBean EventServiceClient events;
	@MockitoBean EventInventoryClient inventory;
	private MockMvc mvc;
	private final UUID buyer = UUID.randomUUID();
	private final List<Long> transactionIds = new ArrayList<>();
	private long nextId = Math.abs(UUID.randomUUID().getMostSignificantBits() % 1000000000000L) + 1;

	@BeforeEach void setup() { mvc = MockMvcBuilders.webAppContextSetup(context).build(); when(inventory.status(any())).thenReturn(new EventInventoryClient.ReservationStatus("RESERVED", Instant.now())); }
	@AfterEach void clean() {
		transactionIds.forEach(id -> db.update("DELETE FROM sepay_transactions WHERE provider_id=?", id));
		db.update("DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)", buyer);
		db.update("DELETE FROM bookings WHERE user_id=?", buyer);
	}

	@Test void authenticatedWebhookMatchesOnceAndRejectsUnauthorized() throws Exception {
		UUID order = booking();
		long id = id();
		String json = json(id, order, 10000, "in", "123456");
		mvc.perform(post("/api/webhooks/sepay").contentType("application/json").content(json))
				.andExpect(status().isUnauthorized());
		assertEquals("RESERVED", state(order));
		mvc.perform(post("/api/webhooks/sepay").header("Authorization", "Apikey test-key").contentType("application/json").content(json))
				.andExpect(status().isCreated());
		mvc.perform(post("/api/webhooks/sepay").header("Authorization", "Apikey test-key").contentType("application/json").content(json))
				.andExpect(status().isCreated());
		assertEquals("CONFIRMED", state(order));
		assertEquals("MATCHED", outcome(id));
		assertEquals(1, db.queryForObject("SELECT count(*) FROM sepay_transactions WHERE provider_id=?", Integer.class, id));
		long second = id();
		payments.receive(payload(second, order, "10000", "in", "123456"));
		assertEquals("REVIEW", outcome(second));
	}

	@Test void wrongAmountAccountDirectionAndLatePaymentGoToReview() {
		UUID order = booking();
		for (var request : List.of(payload(id(), order, "9999", "in", "123456"),
				payload(id(), order, "10000", "out", "123456"), payload(id(), order, "10000", "in", "different"))) {
			payments.receive(request);
			assertEquals("REVIEW", outcome(request.id()));
		}
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?", java.sql.Timestamp.from(Instant.now().minusSeconds(1)), order);
		var late = payload(id(), order, "10000", "in", "123456");
		payments.receive(late);
		assertEquals("REVIEW", outcome(late.id()));
		assertEquals("RESERVED", state(order));
	}

	@RepeatedTest(10) void webhookAndCancelRaceNeverConfirmAReleasedOrder() throws Exception {
		UUID order = booking();
		var webhook = payload(id(), order, "10000", "in", "123456");
		var gate = new CountDownLatch(1);
		var executor = Executors.newFixedThreadPool(2);
		try {
			var paid = executor.submit(() -> { gate.await(); payments.receive(webhook); return null; });
			var cancel = executor.submit(() -> { gate.await(); try { saga.cancelBooking(order); } catch (RuntimeException ignored) {} return null; });
			gate.countDown(); paid.get(20, TimeUnit.SECONDS); cancel.get(20, TimeUnit.SECONDS);
			String status = state(order);
			if (status.equals("CONFIRMED")) assertEquals("MATCHED", outcome(webhook.id()));
			else { assertEquals("CANCELLED", status); assertEquals("REVIEW", outcome(webhook.id())); }
		} finally { executor.shutdownNow(); }
	}

	@Test void releasedInventoryIsNotConfirmedAndUnavailableInventoryCanRetry() {
		UUID order = booking();
		var released = payload(id(), order, "10000", "in", "123456");
		when(inventory.status(order)).thenReturn(new EventInventoryClient.ReservationStatus("RELEASED", Instant.now()));
		payments.receive(released);
		assertEquals("REVIEW", outcome(released.id()));
		assertEquals("RESERVED", state(order));
		var retry = payload(id(), order, "10000", "in", "123456");
		doThrow(new RuntimeException("offline")).when(inventory).status(order);
		assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> payments.receive(retry));
		assertEquals(0, db.queryForObject("SELECT count(*) FROM sepay_transactions WHERE provider_id=?", Integer.class, retry.id()));
		doReturn(new EventInventoryClient.ReservationStatus("RESERVED", Instant.now())).when(inventory).status(order);
		payments.receive(retry);
		assertEquals("MATCHED", outcome(retry.id()));
	}

	@RepeatedTest(10) void webhookRacingExpiryCannotConfirmAfterStockIsReleased() throws Exception {
		UUID order = booking();
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?", java.sql.Timestamp.from(Instant.now().minusSeconds(1)), order);
		var webhook = payload(id(), order, "10000", "in", "123456");
		var gate = new CountDownLatch(1);
		var executor = Executors.newFixedThreadPool(2);
		try {
			var paid = executor.submit(() -> { gate.await(); payments.receive(webhook); return null; });
			var expiry = executor.submit(() -> { gate.await(); query.getById(order); return null; });
			gate.countDown(); paid.get(20, TimeUnit.SECONDS); expiry.get(20, TimeUnit.SECONDS);
			assertEquals("CANCELLED", state(order));
			assertEquals("REVIEW", outcome(webhook.id()));
		} finally { executor.shutdownNow(); }
	}

	@Test void deadlinePassingWhileCheckingInventoryDoesNotConfirm() {
		UUID order = booking();
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?", java.sql.Timestamp.from(Instant.now().plusMillis(1100)), order);
		var webhook = payload(id(), order, "10000", "in", "123456");
		when(inventory.status(order)).thenAnswer(invocation -> {
			Thread.sleep(1500);
			return new EventInventoryClient.ReservationStatus("RESERVED", Instant.now());
		});
		payments.receive(webhook);
		assertEquals("REVIEW", outcome(webhook.id()));
		assertEquals("RESERVED", state(order));
	}

	private UUID booking() {
		var order=store.createPending(buyer, UUID.randomUUID(), new BigDecimal("10000"), List.of(new ValidatedLine(UUID.randomUUID(), 1, new BigDecimal("10000"))));
		store.markReserved(order.getId());
		return order.getId();
	}
	private long id() { long id = nextId++; transactionIds.add(id); return id; }
	private String state(UUID id) { return db.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, id); }
	private String outcome(long id) { return db.queryForObject("SELECT outcome FROM sepay_transactions WHERE provider_id=?", String.class, id); }
	private SepayWebhookRequest payload(long id, UUID order, String amount, String direction, String account) {
		return new SepayWebhookRequest(id,"VPBank",DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(Instant.now()),account,null,SepayPaymentService.reference(order),direction,new BigDecimal(amount),"test-reference");
	}
	private String json(long id, UUID order, int amount, String direction, String account) {
		var p=payload(id,order,Integer.toString(amount),direction,account);
		return "{\"id\":"+id+",\"gateway\":\"VPBank\",\"transactionDate\":\""+p.transactionDate()+"\",\"accountNumber\":\""+account+"\",\"transferType\":\""+direction+"\",\"transferAmount\":"+amount+",\"content\":\""+p.content()+"\"}";
	}
}
