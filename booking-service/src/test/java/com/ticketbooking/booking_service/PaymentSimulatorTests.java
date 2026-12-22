package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.service.SepayPaymentService;
import org.springframework.web.server.ResponseStatusException;
import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.UserDto;
import com.ticketbooking.booking_service.saga.SagaBookingStore;
import com.ticketbooking.booking_service.service.BookingValidationService.ValidatedLine;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = { "eventpass.simulator.enabled=true", "eventpass.sepay.api-key=",
		"eventpass.sepay.account=", "eventpass.sepay.bank=", "eventpass.checkout.enabled=false" })
@ActiveProfiles("payment-demo")
class PaymentSimulatorTests {

	private static final String ROUTE = "/api/bookings/admin/payment-simulator";

	@Autowired
	WebApplicationContext context;

	@Autowired
	SagaBookingStore store;

	@Autowired
	JdbcTemplate db;

	@MockitoBean
	UserServiceClient users;

	@MockitoBean
	EventInventoryClient inventory;

	private final UUID buyer = UUID.randomUUID();

	private MockMvc mvc;

	@BeforeEach
	void setup() {
		mvc = MockMvcBuilders.webAppContextSetup(context).build();
		var admin = new UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		var customer = new UserDto();
		customer.setId(buyer);
		customer.setRole("USER");
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		when(users.currentUser("Bearer buyer")).thenReturn(customer);
		when(inventory.status(any())).thenReturn(new EventInventoryClient.ReservationStatus("RESERVED", Instant.now()));
		when(inventory.eventState(any())).thenReturn(new EventInventoryClient.EventState("PUBLISHED", null));
	}

	private UUID order(String dataset) {
		var price = new BigDecimal("10000");
		var booking = store.createPending(buyer, UUID.randomUUID(), price,
				List.of(new ValidatedLine(UUID.randomUUID(), 1, price)), null, null, null, dataset);
		store.markReserved(booking.getId());
		return booking.getId();
	}

	private org.springframework.test.web.servlet.ResultActions simulate(UUID id, String scenario, String role)
			throws Exception {
		return mvc.perform(post(ROUTE).header("Authorization", "Bearer " + role)
			.contentType("application/json")
			.content("{\"bookingId\":\"" + id + "\",\"scenario\":\"" + scenario + "\"}"));
	}

	@AfterEach
	void cleanup() {
		db.update("DELETE FROM sepay_transactions WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)",
				buyer);
		db.update("DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)", buyer);
		db.update("DELETE FROM bookings WHERE user_id=?", buyer);
	}

	@Test
	void rejectsUnauthorizedTrafficAndNonDemoOrders() throws Exception {
		var demo = order("DEMO");
		mvc.perform(post(ROUTE).contentType("application/json")
			.content("{\"bookingId\":\"" + demo + "\",\"scenario\":\"SUCCESS\"}")).andExpect(status().isUnauthorized());
		simulate(demo, "SUCCESS", "buyer").andExpect(status().isForbidden());
		simulate(demo, "DUPLICATE", "admin").andExpect(status().isConflict());
		simulate(demo, "LATE", "admin").andExpect(status().isConflict());
		for (String dataset : List.of("REAL", "ACCEPTANCE")) {
			simulate(order(dataset), "SUCCESS", "admin").andExpect(status().isForbidden());
		}
		assertEquals(0, db.queryForObject("SELECT count(*) FROM bookings WHERE user_id=? AND status <> 'RESERVED'",
				Integer.class, buyer));
	}

	@Test
	void wrongReferenceCannotBeReassignedToRealOrder() throws Exception {
		var demo = order("DEMO");
		var real = order("REAL");
		simulate(demo, "WRONG_CONTENT", "admin").andExpect(status().isOk())
			.andExpect(jsonPath("$.reason").value("INVALID_REFERENCE"));
		String identity = "eventpass-simulator:" + demo + ":WRONG_CONTENT";
		Long provider = db.queryForObject("SELECT provider_id FROM sepay_transactions WHERE reference_code=?",
				Long.class, identity);
		try {
			mvc.perform(
					post("/api/bookings/reconciliation/{id}/approve", provider).header("Authorization", "Bearer admin")
						.contentType("application/json")
						.content("{\"bookingId\":\"" + real + "\",\"reason\":\"test\"}"))
				.andExpect(status().isForbidden());
			assertEquals("REVIEW",
					db.queryForObject(
							"SELECT outcome FROM sepay_transactions WHERE provider_id=? AND booking_id IS NULL",
							String.class, provider));
		}
		finally {
			db.update("DELETE FROM sepay_transactions WHERE provider_id=?", provider);
		}
	}

	@Test
	void profileAndFlagAreBothRequiredAndRealCredentialsAreIncompatible() {
		var env = new org.springframework.mock.env.MockEnvironment();
		var tx = context.getBean(org.springframework.transaction.PlatformTransactionManager.class);
		var id = UUID.randomUUID();
		var scenario = SepayPaymentService.Scenario.SUCCESS;
		var flagOnly = new SepayPaymentService(db, null, inventory, "", "", "", false, tx, null, env, "true");
		assertEquals(404,
				assertThrows(ResponseStatusException.class, () -> flagOnly.receive(id, scenario)).getStatusCode()
					.value());
		env.setActiveProfiles("payment-demo");
		var profileOnly = new SepayPaymentService(db, null, inventory, "", "", "", false, tx, null, env, "false");
		assertEquals(404,
				assertThrows(ResponseStatusException.class, () -> profileOnly.receive(id, scenario)).getStatusCode()
					.value());
		assertThrows(IllegalStateException.class,
				() -> new SepayPaymentService(db, null, inventory, "configured", "", "", false, tx, null, env, "true"));
		assertThrows(IllegalStateException.class,
				() -> new SepayPaymentService(db, null, inventory, "", "", "", true, tx, null, env, "true"));
	}

	@Test
	void noBankOrQrAndDuplicateDoesNotIssueMoreTickets() throws Exception {
		var demo = order("DEMO");
		mvc.perform(get("/api/bookings/{id}/payment-info", demo).header("Authorization", "Bearer buyer"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.bank").value("SIMULATOR"))
			.andExpect(jsonPath("$.account").value(""))
			.andExpect(jsonPath("$.qrUrl").value(""));
		for (String scenario : List.of("SUCCESS", "DUPLICATE", "SUCCESS")) {
			simulate(demo, scenario, "admin").andExpect(status().isOk())
				.andExpect(jsonPath("$.outcome").value("MATCHED"));
		}
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, demo));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM sepay_transactions WHERE booking_id=?", Integer.class, demo));
	}

	@Test
	void usesRealReconciliationRulesForAmountsAndLatePayments() throws Exception {
		for (String scenario : List.of("UNDERPAY", "OVERPAY", "LATE")) {
			var demo = order("DEMO");
			if ("LATE".equals(scenario)) {
				db.update(
						"UPDATE bookings SET booking_time=now()-interval '6 min', reserved_until=now()-interval '1 min' WHERE id=?",
						demo);
			}
			simulate(demo, scenario, "admin").andExpect(status().isOk())
				.andExpect(jsonPath("$.outcome").value("REVIEW"))
				.andExpect(jsonPath("$.reason")
					.value("LATE".equals(scenario) ? "OUTSIDE_RESERVATION" : "AMOUNT_MISMATCH"));
			assertEquals(0,
					db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, demo));
		}
	}

}
