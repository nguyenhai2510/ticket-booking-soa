package com.ticketbooking.event_service;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = { "eureka.client.enabled=false",
		"eventpass.inventory.key=test-inventory-key-12345678901234567890" })
@Transactional
class BrandingIntegrationTests {

	@Autowired
	WebApplicationContext context;

	@Autowired
	JdbcTemplate db;

	@Autowired
	@org.springframework.beans.factory.annotation.Qualifier("verifyInventoryLedger")
	org.springframework.boot.ApplicationRunner schemaGuard;

	@MockitoBean(name = "userSessions")
	RestTemplate users;

	MockMvc mvc;

	UUID admin = UUID.randomUUID();

	@BeforeEach
	void setup() {
		mvc = MockMvcBuilders.webAppContextSetup(context).build();
		when(users.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class))).thenAnswer(call -> {
			HttpEntity<?> req = call.getArgument(2);
			String token = req.getHeaders().getFirst("Authorization");
			return ResponseEntity
				.ok(Map.of("id", admin.toString(), "role", "Bearer admin".equals(token) ? "ADMIN" : "USER"));
		});
	}

	private MockMultipartFile settings(long version, boolean confirmed, String name) {
		String json = "{\"siteName\":\"" + name
				+ "\",\"primaryColor\":\"#123456\",\"contactEmail\":\"test@example.org\",\"contactPhone\":\"\",\"address\":\"\",\"facebookUrl\":\"https://example.org/a\",\"instagramUrl\":\"\",\"privacyPolicy\":\"Nội dung\",\"termsPolicy\":\"\",\"version\":"
				+ version + ",\"confirmed\":" + confirmed + ",\"removeLogo\":false,\"removeFavicon\":false}";
		return new MockMultipartFile("settings", "settings.json", "application/json",
				json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	@Test
	void settingsRequireAdminPersistAndRejectStaleOrUnconfirmedAndInvalidImage() throws Exception {
		long version = db.queryForObject("SELECT version FROM site_branding WHERE id=1", Long.class);
		mvc.perform(multipart(HttpMethod.PUT, "/api/events/admin/branding").file(settings(version, true, "Test")))
			.andExpect(status().isUnauthorized());
		mvc.perform(multipart(HttpMethod.PUT, "/api/events/admin/branding").file(settings(version, true, "Test"))
			.header("Authorization", "Bearer user")).andExpect(status().isForbidden());
		mvc.perform(multipart(HttpMethod.PUT, "/api/events/admin/branding").file(settings(version, false, "Test"))
			.header("Authorization", "Bearer admin")).andExpect(status().isBadRequest());
		mvc.perform(multipart(HttpMethod.PUT, "/api/events/admin/branding").file(settings(version, true, "Test"))
			.file(new MockMultipartFile("logo", "x.png", "image/png", new byte[] { 1, 2, 3 }))
			.header("Authorization", "Bearer admin")).andExpect(status().isBadRequest());
		var out = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", out);
		mvc.perform(multipart(HttpMethod.PUT, "/api/events/admin/branding").file(settings(version, true, "Test Brand"))
			.file(new MockMultipartFile("logo", "x.png", "image/png", out.toByteArray()))
			.file(new MockMultipartFile("favicon", "favicon.png", "image/png", out.toByteArray()))
			.header("Authorization", "Bearer admin"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.version").value(version + 1))
			.andExpect(jsonPath("$.hasLogo").value(true))
			.andExpect(jsonPath("$.hasFavicon").value(true));
		assertEquals(admin,
				db.queryForObject("SELECT actor_id FROM site_branding_audit WHERE version=?", UUID.class, version + 1));
		mvc.perform(get("/api/events/branding"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.siteName").value("Test Brand"))
			.andExpect(jsonPath("$.updatedBy").doesNotExist());
		mvc.perform(get("/api/events/branding/images/logo"))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith("image/png"));
		mvc.perform(get("/api/events/branding/images/favicon")).andExpect(status().isOk());
		mvc.perform(multipart(HttpMethod.PUT, "/api/events/admin/branding").file(settings(version, true, "Stale"))
			.header("Authorization", "Bearer admin")).andExpect(status().isConflict());
	}

	@Test
	void schemaGuardRequiresBrandingSingleton() throws Exception {
		db.update("DELETE FROM site_branding WHERE id=1");
		var error = org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
				() -> schemaGuard.run(null));
		assertEquals("Missing default site branding row", error.getMessage());
	}

	@Test
	void bannersAreAdminManagedAndOnlyActiveArePublic() throws Exception {
		String json = "{\"title\":\"Test banner\",\"imageUrl\":\"https://example.org/banner.png\",\"linkUrl\":\"/events\",\"displayOrder\":4,\"isActive\":true}";
		mvc.perform(post("/api/events/admin/branding/banners").header("Authorization", "Bearer user")
			.contentType("application/json")
			.content(json)).andExpect(status().isForbidden());
		mvc.perform(post("/api/events/admin/branding/banners").header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content(json.replace("/events", "javascript:alert(1)"))).andExpect(status().isBadRequest());
		String body = mvc
			.perform(post("/api/events/admin/branding/banners").header("Authorization", "Bearer admin")
				.contentType("application/json")
				.content(json))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String id = com.jayway.jsonpath.JsonPath.read(body, "$.id");
		mvc.perform(get("/api/events/branding/banners"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].title").value("Test banner"));
		mvc.perform(put("/api/events/admin/branding/banners/" + id).header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content(json.replace("true", "false"))).andExpect(status().isOk());
		mvc.perform(get("/api/events/branding/banners"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(0));
		mvc.perform(delete("/api/events/admin/branding/banners/" + id).header("Authorization", "Bearer admin"))
			.andExpect(status().isNoContent());
	}

}
