package com.ticketbooking.user_service;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.*;
import jakarta.mail.Message;
import static org.awaitility.Awaitility.await;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = { "spring.mail.host=127.0.0.1", "spring.mail.properties.mail.smtp.localhost=localhost",
		"spring.mail.properties.mail.smtp.auth=false", "spring.mail.properties.mail.smtp.starttls.enable=false",
		"spring.mail.properties.mail.smtp.starttls.required=false", "eventpass.web.url=http://localhost:5173",
		"eventpass.mail.from=accounts@example.test" })
class AccountLinkTests {

	private static final GreenMail smtp = new GreenMail(new ServerSetup(0, "127.0.0.1", "smtp"));

	private static final ObjectMapper json = new ObjectMapper();

	private final String name = UUID.randomUUID().toString();

	private final String email = name + "@example.test";

	private MockMvc mvc;

	private String bearer;

	@Autowired
	JdbcTemplate db;

	@DynamicPropertySource
	static void smtpPort(DynamicPropertyRegistry registry) {
		smtp.start();
		registry.add("spring.mail.port", () -> smtp.getSmtp().getPort());
	}

	@AfterAll
	static void stopMail() {
		smtp.stop();
	}

	@BeforeEach
	void register(@Autowired WebApplicationContext context) throws Exception {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		send("register", Map.of("username", name, "email", email, "password", "initial-pass"), 201);
		bearer = login("initial-pass");
	}

	@AfterEach
	void cleanup() throws Exception {
		db.update("delete from users where email = ?", email);
		smtp.purgeEmailFromAllMailboxes();
	}

	private String send(String path, Map<String, String> data, int expected) throws Exception {
		var request = post("/api/users/" + path).contentType("application/json").content(json.writeValueAsString(data));
		if (bearer != null && (path.equals("change-password") || path.equals("resend-verification"))) {
			request.header("Authorization", bearer);
		}
		return mvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
	}

	private String login(String password) throws Exception {
		String response = send("login", Map.of("username", email, "password", password), 200);
		return "Bearer " + json.readTree(response).get("token").asString();
	}

	private List<Message> inbox() throws Exception {
		List<Message> messages = new ArrayList<>();
		for (var message : smtp.getReceivedMessages()) {
			if (email.equals(message.getAllRecipients()[0].toString()))
				messages.add(message);
		}
		return messages;
	}

	private String link(int number, String path) throws Exception {
		await().atMost(25, TimeUnit.SECONDS).until(() -> inbox().size() >= number);
		var message = inbox().get(number - 1);
		assertEquals(email, message.getAllRecipients()[0].toString());
		var match = Pattern.compile("http://localhost:5173/" + path + "#token=([a-f0-9]{64})")
			.matcher(message.getContent().toString());
		assertTrue(match.find());
		return match.group(1);
	}

	@Test
	void verifyResendAndReuse() throws Exception {
		String first = link(1, "verify-email");
		mvc.perform(get("/api/users/me").header("Authorization", bearer))
			.andExpect(jsonPath("$.emailVerified").value(false));
		send("resend-verification", Map.of(), 200);
		assertEquals(1, inbox().size());
		db.update("update users set verification_until=now() - interval '1 minute' where email=?", email);
		send("verify-email", Map.of("token", first), 400);
		send("resend-verification", Map.of(), 200);
		String second = link(2, "verify-email");
		assertNotEquals(first, second);
		send("verify-email", Map.of("token", first), 400);
		send("reset-password", Map.of("token", second, "password", "new-password"), 400);
		send("verify-email", Map.of("token", second), 200);
		send("verify-email", Map.of("token", second), 400);
		mvc.perform(get("/api/users/me").header("Authorization", bearer))
			.andExpect(jsonPath("$.emailVerified").value(true));
	}

	@Test
	void concurrentVerificationOnlySucceedsOnce() throws Exception {
		String payload = json.writeValueAsString(Map.of("token", link(1, "verify-email")));
		var pool = Executors.newFixedThreadPool(2);
		try {
			var start = new CyclicBarrier(2);
			Callable<Integer> verify = () -> {
				start.await(5, TimeUnit.SECONDS);
				return mvc.perform(post("/api/users/verify-email").contentType("application/json").content(payload))
					.andReturn()
					.getResponse()
					.getStatus();
			};
			var first = pool.submit(verify);
			var second = pool.submit(verify);
			assertEquals(List.of(200, 400),
					List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS))
						.stream()
						.sorted()
						.toList());
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void forgotAndReset() throws Exception {
		link(1, "verify-email");
		String unknown = send("forgot-password", Map.of("email", "unknown-" + email), 200);
		assertEquals(unknown, send("forgot-password", Map.of("email", email), 200));
		String token = link(2, "reset-password");
		send("verify-email", Map.of("token", token), 400);
		send("reset-password", Map.of("token", token, "password", "short"), 400);
		var reset = Map.of("token", token, "password", "reset-password");
		send("reset-password", reset, 200);
		send("reset-password", reset, 400);
		mvc.perform(get("/api/users/me").header("Authorization", bearer)).andExpect(status().isUnauthorized());
		send("login", Map.of("username", email, "password", "initial-pass"), 401);
		login("reset-password");
	}

	@Test
	void expiredResetAndAuthenticatedChange() throws Exception {
		link(1, "verify-email");
		send("forgot-password", Map.of("email", email), 200);
		String token = link(2, "reset-password");
		db.update("update users set reset_until=now() - interval '1 minute' where email=?", email);
		send("reset-password", Map.of("token", token, "password", "wrong-pass"), 400);
		send("forgot-password", Map.of("email", email), 200);
		String pending = link(3, "reset-password");
		send("change-password", Map.of("currentPassword", "wrong", "password", "new-password"), 400);
		var change = Map.of("currentPassword", "initial-pass", "password", "new-password");
		send("change-password", change, 200);
		send("change-password", change, 401);
		send("reset-password", Map.of("token", pending, "password", "wrong-pass"), 400);
		login("new-password");
		bearer = null;
		send("change-password", change, 401);
		send("resend-verification", Map.of(), 401);
	}

}
