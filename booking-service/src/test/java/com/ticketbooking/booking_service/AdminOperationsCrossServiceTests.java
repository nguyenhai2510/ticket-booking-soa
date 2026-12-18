package com.ticketbooking.booking_service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.InventoryItemDto;
import com.ticketbooking.booking_service.client.dto.InventoryRequest;
import com.ticketbooking.booking_service.client.dto.UserDto;
import com.ticketbooking.booking_service.saga.SagaBookingStore;
import com.ticketbooking.booking_service.service.BookingValidationService.ValidatedLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.WebApplicationContext;

@EnabledIfEnvironmentVariable(named = "EVENTPASS_RUN_CROSS_SERVICE_TEST", matches = "true")
@SpringBootTest(properties = { "eventpass.event-change.interval-ms=3600000" })
class AdminOperationsCrossServiceTests {

	@Autowired
	WebApplicationContext context;

	@Autowired
	JdbcTemplate db;

	@Autowired
	SagaBookingStore store;

	@MockitoBean
	UserServiceClient users;

	@MockitoBean
	EventInventoryClient inventory;

	@MockitoBean
	org.springframework.mail.javamail.JavaMailSender sender;

	private final JdbcTemplate eventDb = new JdbcTemplate(
			new DriverManagerDataSource("jdbc:postgresql://localhost:55432/db_event", "postgres", "123456"));

	private final RestTemplate http = new RestTemplate();

	private final UUID event = UUID.randomUUID(), category = UUID.randomUUID(), buyer = UUID.randomUUID();

	@Test
	void adminCancellationTombstoneRejectsLateReserveAndPreservesCancelledStatus() throws Exception {
		UUID booking = null;
		try {
			eventDb.update(
					"INSERT INTO events(id,title,location,event_date,sales_start_at,sales_end_at,version,max_tickets_per_order,publication_status) VALUES (?,'Test','Hall','2030-01-01',CURRENT_TIMESTAMP-interval '1 day',CURRENT_TIMESTAMP+interval '1 day',0,10,'PUBLISHED')",
					event);
			eventDb.update(
					"INSERT INTO ticket_categories(id,event_id,name,price,total_quantity,available_quantity,version) VALUES (?,?,'Test',10000,1,1,0)",
					category, event);
			booking = store
				.createPending(buyer, event, new BigDecimal("10000"),
						List.of(new ValidatedLine(category, 1, new BigDecimal("10000"))))
				.getId();
			var request = new InventoryRequest();
			request.setBookingId(booking);
			request.setItems(List.of(new InventoryItemDto(category, 1)));
			var headers = new HttpHeaders();
			headers.set("X-Inventory-Key", "test-inventory-key-12345678901234567890");
			doAnswer(call -> {
				http.postForEntity("http://localhost:8082/api/inventory/abandon",
						new HttpEntity<>(call.getArgument(0), headers), Void.class);
				return null;
			}).when(inventory).abandon(any());
			var admin = new UserDto();
			admin.setId(UUID.randomUUID());
			admin.setRole("ADMIN");
			when(users.currentUser("Bearer admin")).thenReturn(admin);
			var mvc = MockMvcBuilders.webAppContextSetup(context).build();
			mvc.perform(
					post("/api/bookings/admin/orders/" + booking + "/cancel").header("Authorization", "Bearer admin")
						.contentType("application/json")
						.content("{\"confirmed\":true,\"reason\":\"Buyer request\"}"))
				.andExpect(status().isOk());
			assertThrows(org.springframework.web.client.HttpClientErrorException.BadRequest.class,
					() -> http.postForEntity("http://localhost:8082/api/inventory/reserve",
							new HttpEntity<>(request, headers), Void.class));
			store.markStatus(booking, com.ticketbooking.booking_service.entity.BookingStatus.FAILED);
			assertEquals("CANCELLED",
					db.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, booking));
			assertEquals("RELEASED", eventDb
				.queryForObject("SELECT state FROM inventory_reservations WHERE booking_id=?", String.class, booking));
			assertEquals(1, eventDb.queryForObject("SELECT available_quantity FROM ticket_categories WHERE id=?",
					Integer.class, category));
		}
		finally {
			if (booking != null) {
				db.update("DELETE FROM booking_admin_actions WHERE booking_id=?", booking);
				db.update("DELETE FROM booking_items WHERE booking_id=?", booking);
				db.update("DELETE FROM bookings WHERE id=?", booking);
				eventDb.update("DELETE FROM inventory_reservations WHERE booking_id=?", booking);
			}
			eventDb.update("DELETE FROM ticket_categories WHERE id=?", category);
			eventDb.update("DELETE FROM events WHERE id=?", event);
		}
	}

}
