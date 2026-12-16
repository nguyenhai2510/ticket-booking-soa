package com.ticketbooking.user_service;

import com.ticketbooking.user_service.config.SessionTokens;
import com.ticketbooking.user_service.dto.RegisterRequest;
import com.ticketbooking.user_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "eventpass.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Transactional
class JwtSessionTests {

	@Autowired
	WebApplicationContext context;

	@Autowired
	UserService users;

	@Test
	void loginAndRejectInvalidSessions() throws Exception {
		MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		RegisterRequest request = new RegisterRequest();
		request.setUsername(UUID.randomUUID().toString());
		request.setEmail(request.getUsername() + "@example.test");
		request.setPassword("test-password");
		var account = users.register(request);
		String payload = """
				{"username":"%s","password":"test-password"}
				""".formatted(request.getEmail());
		mvc.perform(post("/api/users/login").contentType("application/json")
			.content(payload.replace("test-password", "wrong"))).andExpect(status().isUnauthorized());
		String body = mvc.perform(post("/api/users/login").contentType("application/json").content(payload))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.expiresAt").exists())
			.andExpect(jsonPath("$.password").doesNotExist())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String bearer = "Bearer " + new ObjectMapper().readTree(body).get("token").asString();
		mvc.perform(get("/api/users/me").header("Authorization", bearer))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(account.getId().toString()));
		mvc.perform(get("/api/users").header("Authorization", bearer)).andExpect(status().isForbidden());
		mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
		var expired = new SessionTokens("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", Duration.ofMinutes(1),
				java.time.Clock.fixed(java.time.Instant.EPOCH, java.time.ZoneOffset.UTC));
		var foreign = new SessionTokens("", Duration.ofMinutes(1));
		for (String token : java.util.List.of("invalid", expired.issue(account).getTokenValue(),
				foreign.issue(account).getTokenValue())) {
			mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isUnauthorized());
		}
	}

}
