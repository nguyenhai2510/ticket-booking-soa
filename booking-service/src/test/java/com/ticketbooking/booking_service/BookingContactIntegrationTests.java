package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.EventServiceClient;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.EventDetailDto;
import com.ticketbooking.booking_service.client.dto.TicketCategoryDto;
import com.ticketbooking.booking_service.client.dto.UserDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class BookingContactIntegrationTests {
	@Autowired WebApplicationContext context;
	@Autowired JdbcTemplate db;
	@MockitoBean UserServiceClient users;
	@MockitoBean EventServiceClient events;
	@MockitoBean EventInventoryClient inventory;

	@Test void validatesAndStoresContactWithVerifiedEmailAndServerPrices() throws Exception {
		UUID userId = UUID.randomUUID(), eventId = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
		var user = new UserDto(); user.setId(userId); user.setEmail("verified@example.test"); user.setEmailVerified(true);
		when(users.currentUser("Bearer test")).thenReturn(user);
		var a = new TicketCategoryDto(); a.setId(first); a.setAvailableQuantity(5); a.setPrice(new BigDecimal("10000"));
		var b = new TicketCategoryDto(); b.setId(second); b.setAvailableQuantity(5); b.setPrice(new BigDecimal("20000"));
		var event = new EventDetailDto(); event.setId(eventId); event.setSalesStartAt(Instant.now().minusSeconds(10));
		event.setDataset("DEMO");
		event.setSalesEndAt(Instant.now().plusSeconds(300)); event.setTicketCategories(List.of(a, b));
		when(events.getEvent(eventId)).thenReturn(event);
		var mvc = MockMvcBuilders.webAppContextSetup(context).build();
		String base = "\"userId\":\"%s\",\"eventId\":\"%s\",\"items\":[{\"ticketCategoryId\":\"%s\",\"quantity\":2},{\"ticketCategoryId\":\"%s\",\"quantity\":1}]".formatted(userId, eventId, first, second);
		try {
			mvc.perform(post("/api/bookings").header("Authorization", "Bearer test").contentType("application/json").content("{" + base + ",\"contactName\":\"Test\"}"))
					.andExpect(status().isBadRequest());
			mvc.perform(post("/api/bookings").header("Authorization", "Bearer test").contentType("application/json").content("{" + base + ",\"contactName\":\"Test\",\"contactPhone\":\"........\"}"))
					.andExpect(status().isBadRequest());
			String fields = ",\"contactName\":\"  Nguyen Van A  \",\"contactPhone\":\"0901234567\"";
			user.setEmailVerified(false);
			mvc.perform(post("/api/bookings").header("Authorization", "Bearer test").contentType("application/json").content("{" + base + fields + "}"))
					.andExpect(status().isForbidden());
			user.setEmailVerified(true);
			mvc.perform(post("/api/bookings").header("Authorization", "Bearer test").contentType("application/json").content("{" + base + fields + ",\"contactEmail\":\"other@example.test\"}"))
					.andExpect(status().isConflict());
			mvc.perform(post("/api/bookings").header("Authorization", "Bearer test").contentType("application/json").content("{" + base + fields + ",\"expectedTotal\":1}"))
					.andExpect(status().isConflict());
			verify(inventory, never()).reserve(any());
			mvc.perform(post("/api/bookings").header("Authorization", "Bearer test").contentType("application/json").content("{" + base + fields + ",\"contactEmail\":\"verified@example.test\",\"expectedTotal\":40000}"))
					.andExpect(status().isCreated());
			var row = db.queryForMap("SELECT id, dataset, contact_name, contact_email, contact_phone, total_amount, reserved_until FROM bookings WHERE user_id=?", userId);
			assertEquals("DEMO", row.get("dataset"));
			assertEquals("Nguyen Van A", row.get("contact_name"));
			assertEquals("verified@example.test", row.get("contact_email"));
			assertEquals("0901234567", row.get("contact_phone"));
			assertEquals(0, new BigDecimal("40000").compareTo((BigDecimal) row.get("total_amount")));
			assertNotNull(row.get("reserved_until"));
			assertEquals(2, db.queryForObject("SELECT count(*) FROM booking_items WHERE booking_id=?", Integer.class, row.get("id")));
			verify(inventory, times(1)).reserve(any());
			mvc.perform(post("/api/bookings").header("Authorization", "Bearer test").contentType("application/json").content("{" + base + fields + ",\"expectedTotal\":40000}"))
					.andExpect(status().isConflict());
			verify(inventory, times(1)).reserve(any());
		} finally {
			db.update("DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)", userId);
			db.update("DELETE FROM bookings WHERE user_id=?", userId);
		}
	}
}
