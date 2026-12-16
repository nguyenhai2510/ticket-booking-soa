package com.ticketbooking.user_service;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.ObjectMapper;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "eventpass.google.client-id=test-client")
@org.springframework.transaction.annotation.Transactional
class GoogleLoginTests {

	static HttpServer server;
	static RSAKey key;

	MockMvc mvc;

	String subject = UUID.randomUUID().toString();

	String email = subject + "@gmail.com";
	static final String ISS = "https://accounts.google.com";

	@DynamicPropertySource
	static void keys(DynamicPropertyRegistry registry) throws Exception {
		key = new RSAKeyGenerator(2048).keyID("test").generate();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/keys", exchange -> {
			byte[] bytes = new JWKSet(key.toPublicJWK()).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(200, bytes.length);
			try (var body = exchange.getResponseBody()) {
				body.write(bytes);
			}
		});
		server.start();
		registry.add("eventpass.google.jwks", () -> "http://127.0.0.1:" + server.getAddress().getPort() + "/keys");
	}

	@AfterAll
	static void close() {
		server.stop(0);
	}

	@BeforeEach
	void setup(@Autowired WebApplicationContext ctx) {
		mvc = MockMvcBuilders.webAppContextSetup(ctx).apply(springSecurity()).build();
	}

	String sign(String iss, String aud, boolean verified, int seconds) throws Exception {
		var claims = new JWTClaimsSet.Builder().issuer(iss)
			.subject(subject)
			.audience(aud)
			.expirationTime(new Date(System.currentTimeMillis() + seconds * 1000L))
			.claim("email_verified", verified)
			.claim("email", email)
			.build();
		var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), claims);
		jwt.sign(new RSASSASigner(key));
		return jwt.serialize();
	}

	ResultActions login(String token) throws Exception {
		return mvc.perform(post("/api/users/google").contentType("application/json")
			.content("{\"credential\":\"" + token + "\"}"));
	}

	@Test
	void repeatLoginAndConflict() throws Exception {
		String token = sign(ISS, "test-client", true, 300);
		var result = login(token).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("USER")).andReturn();
		var json = new ObjectMapper().readTree(result.getResponse().getContentAsString());
		mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + json.get("token").asString()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.emailVerified").value(true));
		login(token).andExpect(jsonPath("$.id").value(json.get("id").asString()));
		subject = "other";
		email = email.toUpperCase(Locale.ROOT);
		login(sign(ISS, "test-client", true, 300)).andExpect(status().isConflict());
	}

	@Test
	void rejectBadClaimsAndSignature() throws Exception {
		String token = sign(ISS, "test-client", true, 300);
		int i = token.lastIndexOf('.') + 1;
		for (String bad : List.of("invalid",
				token.substring(0, i) + (token.charAt(i) == 'a' ? "b" : "a") + token.substring(i + 1),
				sign(ISS, "other", true, 300), sign("other", "test-client", true, 300),
				sign(ISS, "test-client", false, 300), sign(ISS, "test-client", true, -60)))
			login(bad).andExpect(status().isUnauthorized());
	}

}
