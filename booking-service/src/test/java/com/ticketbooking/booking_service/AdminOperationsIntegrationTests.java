package com.ticketbooking.booking_service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.UserDto;
import com.ticketbooking.booking_service.saga.SagaBookingStore;
import com.ticketbooking.booking_service.service.BookingValidationService.ValidatedLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = { "eventpass.event-change.interval-ms=3600000" })
class AdminOperationsIntegrationTests {

	@Autowired
	WebApplicationContext context;

	@Autowired
	JdbcTemplate db;

	@Autowired
	SagaBookingStore store;

	@Autowired
	com.ticketbooking.booking_service.controller.AdminOperationsController controller;

	@MockitoBean
	UserServiceClient users;

	@MockitoBean
	EventInventoryClient inventory;

	@MockitoBean
	org.springframework.mail.javamail.JavaMailSender sender;

	MockMvc mvc;

	final UUID buyer = UUID.randomUUID(), admin = UUID.randomUUID(), event = UUID.randomUUID(),
			category = UUID.randomUUID();

	final long provider = Math.abs(UUID.randomUUID().getMostSignificantBits() % 1000000000L) + 9007199254740993L;

	@BeforeEach
	void setup() {
		mvc = MockMvcBuilders.webAppContextSetup(context).build();
		UserDto adminUser = new UserDto();
		adminUser.setId(admin);
		adminUser.setRole("ADMIN");
		UserDto normal = new UserDto();
		normal.setId(buyer);
		normal.setRole("USER");
		when(users.currentUser("Bearer admin")).thenReturn(adminUser);
		when(users.currentUser("Bearer user")).thenReturn(normal);
	}

	@AfterEach
	void cleanup() {
		db.update("DELETE FROM booking_admin_actions WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)",
				buyer);
		db.update("DELETE FROM sepay_transactions WHERE provider_id=?", provider);
		db.update("DELETE FROM issued_tickets WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)", buyer);
		db.update("DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)", buyer);
		db.update("DELETE FROM bookings WHERE user_id=?", buyer);
	}

	private UUID pending() {
		return store
			.createPending(buyer, event, new BigDecimal("50000"),
					List.of(new ValidatedLine(category, 1, new BigDecimal("50000"))), "Test Buyer", "ops@example.test",
					"0999999999")
			.getId();
	}

	@Test
	void revenueSummaryRequiresAdminAndCountsEachPaidOrderOnlyOnce() throws Exception {
		UUID id = pending();
		db.update("UPDATE bookings SET status='CONFIRMED' WHERE id=?", id);
		db.update("INSERT INTO sepay_transactions(provider_id,booking_id,transfer_amount,transfer_type,transaction_time,outcome) VALUES (?,?,50000,'in',CURRENT_TIMESTAMP,'MATCHED')", provider, id);
		String path = "/api/bookings/admin/reports/revenue-summary";
		mvc.perform(get(path)).andExpect(status().isUnauthorized());
		mvc.perform(get(path).header("Authorization", "Bearer user")).andExpect(status().isForbidden());
		mvc.perform(get(path).header("Authorization", "Bearer admin").param("dataset", "INVALID"))
			.andExpect(status().isBadRequest());
		mvc.perform(get(path).header("Authorization", "Bearer admin").param("eventId", event.toString()))
			.andExpect(status().isOk()).andExpect(jsonPath("$.paid_orders").value(1))
			.andExpect(jsonPath("$.revenue").value(50000)).andExpect(jsonPath("$.customers").value(1));
		mvc.perform(get(path).header("Authorization", "Bearer admin").param("eventId", event.toString()).param("dataset", "DEMO"))
			.andExpect(status().isOk()).andExpect(jsonPath("$.paid_orders").value(0));
		long second = provider + 1;
		try {
			db.update("INSERT INTO sepay_transactions(provider_id,booking_id,transfer_amount,transfer_type,transaction_time,outcome) VALUES (?,?,50000,'in',CURRENT_TIMESTAMP,'MATCHED')", second, id);
			mvc.perform(get(path).header("Authorization", "Bearer admin").param("eventId", event.toString()))
				.andExpect(status().isOk()).andExpect(jsonPath("$.paid_orders").value(1))
				.andExpect(jsonPath("$.revenue").value(50000));
		}
		finally {
			db.update("DELETE FROM sepay_transactions WHERE provider_id=?", second);
		}
	}

	@Test
	void listsAreAdminOnlyFilterablePagedAndNeverExposeQrSecret() throws Exception {
		UUID id = pending();
		db.update("UPDATE bookings SET status='CONFIRMED' WHERE id=?", id);
		UUID item = db.queryForObject("SELECT id FROM booking_items WHERE booking_id=?", UUID.class, id);
		db.update(
				"INSERT INTO issued_tickets(id,booking_id,booking_item_id,ticket_category_id,ordinal,qr_secret) VALUES (?,?,?,?,1,'test-private-secret')",
				UUID.randomUUID(), id, item, category);
		db.update(
				"INSERT INTO sepay_transactions(provider_id,booking_id,transfer_amount,transfer_type,transaction_time,outcome,content) VALUES (?,?,50000,'in',CURRENT_TIMESTAMP,'REVIEW','test-ref')",
				provider, id);
		for (String path : List.of("orders", "tickets", "transactions")) {
			mvc.perform(get("/api/bookings/admin/" + path)).andExpect(status().isUnauthorized());
			mvc.perform(get("/api/bookings/admin/" + path).header("Authorization", "Bearer user"))
				.andExpect(status().isForbidden());
			String json = mvc
				.perform(get("/api/bookings/admin/" + path).header("Authorization", "Bearer admin")
					.param("eventId", event.toString())
					.param("search", id.toString()))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
				.andExpect(jsonPath("$.items.length()").value(1))
				.andReturn()
				.getResponse()
				.getContentAsString();
			assertFalse(json.contains("test-private-secret"));
		}
		mvc.perform(get("/api/bookings/admin/transactions").header("Authorization", "Bearer admin")
			.param("search", Long.toString(provider)))
			.andExpect(status().isOk()).andExpect(jsonPath("$.items[0].provider_id").value(Long.toString(provider)))
			.andExpect(jsonPath("$.items[0].transfer_amount").value("50000.00"));
		mvc.perform(get("/api/bookings/admin/orders").header("Authorization", "Bearer admin")
			.param("eventId", event.toString())
			.param("status", "CANCELLED")).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
		mvc.perform(get("/api/bookings/admin/orders").header("Authorization", "Bearer admin").param("size", "101"))
			.andExpect(status().isBadRequest());
		UUID second = UUID.randomUUID();
		db.update(
				"INSERT INTO bookings(id,user_id,event_id,total_amount,status,booking_time,contact_email) VALUES (?,?,?,1,'CONFIRMED',CURRENT_TIMESTAMP,'ops2@example.test')",
				second, buyer, event);
		mvc.perform(get("/api/bookings/admin/orders").header("Authorization", "Bearer admin")
			.param("eventId", event.toString())
			.param("size", "1"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.hasNext").value(true));
		mvc.perform(get("/api/bookings/admin/orders").header("Authorization", "Bearer admin")
			.param("eventId", event.toString())
			.param("size", "1")
			.param("page", "1"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.hasNext").value(false));
	}

	@Test
	void cancellationWritesAuditAndRejectsReplayOrUnresolvedPayments() throws Exception {
		UUID id = pending();
		String path = "/api/bookings/admin/orders/" + id + "/cancel";
		mvc.perform(post(path).header("Authorization", "Bearer user")
			.contentType("application/json")
			.content("{\"confirmed\":true,\"reason\":\"test\"}")).andExpect(status().isForbidden());
		mvc.perform(post(path).header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content("{\"confirmed\":false,\"reason\":\"test\"}")).andExpect(status().isBadRequest());
		db.update(
				"INSERT INTO sepay_transactions(provider_id,booking_id,transfer_amount,transfer_type,transaction_time,outcome) VALUES (?,?,50000,'in',CURRENT_TIMESTAMP,'REVIEW')",
				provider, id);
		mvc.perform(post(path).header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content("{\"confirmed\":true,\"reason\":\"test\"}")).andExpect(status().isConflict());
		db.update("UPDATE sepay_transactions SET outcome='RESOLVED_EXTERNALLY' WHERE provider_id=?", provider);
		mvc.perform(post(path).header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content("{\"confirmed\":true,\"reason\":\"Buyer request\"}")).andExpect(status().isOk());
		assertEquals("CANCELLED", db.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, id));
		assertEquals("ADMIN_CANCELLED",
				db.queryForObject("SELECT cancellation_reason FROM bookings WHERE id=?", String.class, id));
		verify(inventory, times(1)).abandon(any());
		mvc.perform(get("/api/bookings/admin/orders/" + id + "/actions").header("Authorization", "Bearer admin"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].reason").value("Buyer request"));
		mvc.perform(post(path).header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content("{\"confirmed\":true,\"reason\":\"again\"}")).andExpect(status().isConflict());
	}

	@Test
	void confirmedOrderIsPreservedAndRemoteFailureLeavesPendingOrderRetryable() throws Exception {
		UUID id = pending();
		doThrow(new RuntimeException("Event unavailable")).doNothing().when(inventory).abandon(any());
		assertThrows(RuntimeException.class,
				() -> controller.cancel("Bearer admin", id,
						new com.ticketbooking.booking_service.controller.AdminOperationsController.CancelRequest(true,
								"Requested")));
		assertEquals("PENDING", db.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, id));
		assertEquals(0,
				db.queryForObject("SELECT count(*) FROM booking_admin_actions WHERE booking_id=?", Integer.class, id));
		controller.cancel("Bearer admin", id,
				new com.ticketbooking.booking_service.controller.AdminOperationsController.CancelRequest(true,
						"Requested"));
		assertEquals("CANCELLED", db.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, id));
		db.update("UPDATE bookings SET status='CONFIRMED' WHERE id=?", id);
		mvc.perform(post("/api/bookings/admin/orders/" + id + "/cancel").header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content("{\"confirmed\":true,\"reason\":\"test\"}")).andExpect(status().isConflict());
		assertEquals("CONFIRMED", db.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, id));
	}

}
