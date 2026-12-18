package com.ticketbooking.event_service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "eventpass.inventory.key=test-inventory-key-12345678901234567890")
class EventDraftIntegrationTests {

	@Autowired
	WebApplicationContext context;

	@Autowired
	JdbcTemplate db;

	@Autowired
	com.ticketbooking.event_service.service.InventoryService inventory;

	@MockitoBean(name = "userSessions")
	RestTemplate users;

	MockMvc mvc;

	@BeforeEach
	void setup() {
		mvc = MockMvcBuilders.webAppContextSetup(context).build();
		when(users.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
			.thenAnswer(invocation -> {
				HttpEntity<?> request = invocation.getArgument(2);
				String bearer = request.getHeaders().getFirst("Authorization");
				return ResponseEntity.ok(Map.of("id", UUID.randomUUID().toString(), "role",
						"Bearer admin".equals(bearer) ? "ADMIN" : "USER"));
			});
	}

	@Test
	void draftIsPrivateEditableAndPublishedOnlyWhenComplete() throws Exception {
		mvc.perform(post("/api/events/admin/drafts").contentType("application/json").content("{}"))
			.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/events/admin/drafts").header("Authorization", "Bearer user")
			.contentType("application/json")
			.content("{}")).andExpect(status().isForbidden());
		String response = mvc
			.perform(post("/api/events/admin/drafts").header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content("{\"dataset\":\"DEMO\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.publicationStatus").value("DRAFT"))
			.andReturn()
			.getResponse()
			.getContentAsString();
		UUID id = UUID.fromString(JsonPath.read(response, "$.id"));
		int version = JsonPath.read(response, "$.version");
		UUID imageId = null;
		try {
			mvc.perform(get("/api/events/" + id)).andExpect(status().isNotFound());
			String publicList = mvc.perform(get("/api/events"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
			assertFalse(publicList.contains(id.toString()));
			mvc.perform(get("/api/events/admin/" + id).header("Authorization", "Bearer user"))
				.andExpect(status().isForbidden());
			mvc.perform(get("/api/events/admin/" + id).header("Authorization", "Bearer admin"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.dataset").value("REAL"));
			mvc.perform(post("/api/events/admin/drafts/" + id + "/publish").header("Authorization", "Bearer admin"))
				.andExpect(status().isBadRequest());
			mvc.perform(multipart("/api/events/admin/images")
				.file(new MockMultipartFile("file", "bad.png", "image/png", new byte[] { 1, 2, 3 }))
				.header("Authorization", "Bearer admin")).andExpect(status().isBadRequest());
			var out = new ByteArrayOutputStream();
			ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", out);
			var file = new MockMultipartFile("file", "poster.png", "image/png", out.toByteArray());
			String upload = mvc
				.perform(multipart("/api/events/admin/images").file(file).header("Authorization", "Bearer admin"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			String imageUrl = JsonPath.read(upload, "$.imageUrl");
			imageId = UUID.fromString(imageUrl.substring(imageUrl.lastIndexOf('/') + 1));
			mvc.perform(get(imageUrl)).andExpect(status().isNotFound());
			mvc.perform(get("/api/events/admin/images/" + imageId).header("Authorization", "Bearer admin"))
				.andExpect(status().isOk());
			String json = """
					{"version":%d,"title":"Test Event","description":"Details","category":"Âm nhạc","location":"Hall",
					 "eventDate":"2030-01-01T19:00:00","eventEndAt":"2030-01-01T22:00:00","salesStartAt":"2029-01-01T00:00:00Z","salesEndAt":"2029-12-31T00:00:00Z",
					 "mapUrl":"https://example.test/map","contactInfo":"Contact","terms":"Terms","featured":true,
					 "imageUrl":"%s","maxTicketsPerOrder":5,
					 "ticketCategories":[{"name":"VIP","price":100000,"totalQuantity":3,"benefits":"Seat"}]}
					"""
				.formatted(version, imageUrl);
			mvc.perform(put("/api/events/admin/drafts/" + id).header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content(json))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ticketCategories[0].availableQuantity").value(3));
			mvc.perform(put("/api/events/admin/drafts/" + id).header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content(json)).andExpect(status().isConflict());
			UUID categoryId = db.queryForObject("SELECT id FROM ticket_categories WHERE event_id=?", UUID.class, id);
			var item = new com.ticketbooking.event_service.dto.InventoryItemRequest();
			item.setTicketCategoryId(categoryId);
			item.setQuantity(1);
			var reservation = new com.ticketbooking.event_service.dto.InventoryRequest();
			reservation.setBookingId(UUID.randomUUID());
			reservation.setItems(java.util.List.of(item));
			assertThrows(IllegalArgumentException.class, () -> inventory.reserve(reservation));
			assertEquals(0, db.queryForObject("SELECT count(*) FROM inventory_reservations WHERE booking_id=?",
					Integer.class, reservation.getBookingId()));
			mvc.perform(post("/api/events/admin/drafts/" + id + "/publish").header("Authorization", "Bearer admin"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.publicationStatus").value("PUBLISHED"));
			String capacityUrl = "/api/events/admin/" + id + "/categories/" + categoryId + "/capacity";
			mvc.perform(put(capacityUrl).contentType("application/json").content("{\"totalQuantity\":5}"))
				.andExpect(status().isUnauthorized());
			mvc.perform(put(capacityUrl).header("Authorization", "Bearer user")
				.contentType("application/json")
				.content("{\"totalQuantity\":5}")).andExpect(status().isForbidden());
			mvc.perform(put(capacityUrl).header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content("{\"totalQuantity\":5}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.availableQuantity").value(5));
			mvc.perform(get("/api/events/" + id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.featured").value(true))
				.andExpect(jsonPath("$.ticketCategories[0].benefits").value("Seat"));
			mvc.perform(get(imageUrl)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
			mvc.perform(put("/api/events/admin/drafts/" + id).header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content(json)).andExpect(status().isConflict());
			mvc.perform(delete("/api/events/" + id).header("Authorization", "Bearer admin"))
				.andExpect(status().isConflict());
			String published = mvc.perform(get("/api/events/admin/" + id).header("Authorization", "Bearer admin"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
			int publishedVersion = JsonPath.read(published, "$.version");
			String change = """
					{"version":%d,"confirmed":true,"reason":"New venue","eventDate":"2030-01-02T19:00:00",
					 "eventEndAt":"2030-01-02T22:00:00","location":"New Hall","mapUrl":"https://example.test/new"}
					""".formatted(publishedVersion);
			mvc.perform(put("/api/events/admin/" + id + "/schedule").header("Authorization", "Bearer user")
				.contentType("application/json")
				.content(change)).andExpect(status().isForbidden());
			mvc.perform(put("/api/events/admin/" + id + "/schedule").header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content(change.replace("\"confirmed\":true", "\"confirmed\":false")))
				.andExpect(status().isBadRequest());
			String changed = mvc
				.perform(put("/api/events/admin/" + id + "/schedule").header("Authorization", "Bearer admin")
					.contentType("application/json")
					.content(change))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.location").value("New Hall"))
				.andReturn()
				.getResponse()
				.getContentAsString();
			mvc.perform(put("/api/events/admin/" + id + "/schedule").header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content(change)).andExpect(status().isConflict());
			mvc.perform(get("/api/events/admin/" + id + "/changes").header("Authorization", "Bearer admin"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].reason").value("New venue"));
			int updatedVersion = JsonPath.read(changed, "$.version");
			mvc.perform(post("/api/events/admin/" + id + "/cancel").header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content("{\"version\":" + updatedVersion + ",\"confirmed\":true,\"reason\":\"Weather\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lifecycleStatus").value("CANCELLED"));
			mvc.perform(get("/api/events/" + id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.publicationStatus").value("CANCELLED"));
			assertThrows(IllegalArgumentException.class, () -> inventory.reserve(reservation));
			assertEquals(2,
					db.queryForObject("SELECT count(*) FROM event_changes WHERE event_id=?", Integer.class, id));
			UUID changeId = db.queryForObject("SELECT id FROM event_changes WHERE event_id=? AND kind='CANCELLED'",
					UUID.class, id);
			mvc.perform(get("/api/inventory/changes")).andExpect(status().isForbidden());
			String pending = mvc
				.perform(get("/api/inventory/changes").header("X-Inventory-Key",
						"test-inventory-key-12345678901234567890"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
			assertTrue(pending.contains(changeId.toString()));
			mvc.perform(post("/api/inventory/changes/" + changeId + "/ack").header("X-Inventory-Key",
					"test-inventory-key-12345678901234567890"))
				.andExpect(status().isOk());
			assertNotNull(db.queryForObject("SELECT delivered_at FROM event_changes WHERE id=?",
					java.sql.Timestamp.class, changeId));
		}
		finally {
			db.update("DELETE FROM event_changes WHERE event_id=?", id);
			db.update("DELETE FROM ticket_categories WHERE event_id=?", id);
			db.update("DELETE FROM events WHERE id=?", id);
			if (imageId != null)
				db.update("DELETE FROM event_images WHERE id=?", imageId);
		}
	}

}
