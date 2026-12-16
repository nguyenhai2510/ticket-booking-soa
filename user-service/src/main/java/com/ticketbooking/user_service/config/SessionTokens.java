package com.ticketbooking.user_service.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.ticketbooking.user_service.dto.UserResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

@Component
public class SessionTokens {

	private static final String ISSUER = "eventpass";

	private final NimbusJwtEncoder encoder;

	private final NimbusJwtDecoder decoder;

	private final Duration lifetime;

	private final java.time.Clock clock;

	@org.springframework.beans.factory.annotation.Autowired

	public SessionTokens(@Value("${eventpass.jwt.secret:}") String secret,
			@Value("${eventpass.jwt.lifetime:PT30M}") Duration lifetime) throws Exception {
		this(secret, lifetime, java.time.Clock.systemUTC());
	}

	public SessionTokens(String secret, Duration lifetime, java.time.Clock clock) throws Exception {
		this.clock = clock;
		SecretKey key;
		if (secret.isBlank()) {
			// Single-instance local development. Restarting the process invalidates
			// sessions.
			key = KeyGenerator.getInstance("HmacSHA256").generateKey();
		}
		else {
			byte[] bytes = Base64.getDecoder().decode(secret);
			if (bytes.length < 32) {
				throw new IllegalArgumentException("EVENTPASS_JWT_SECRET requires at least 32 random bytes in Base64");
			}
			key = new SecretKeySpec(bytes, "HmacSHA256");
		}
		this.lifetime = lifetime;
		encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
		decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtIssuerValidator(ISSUER),
				new JwtTimestampValidator(Duration.ZERO),
				new JwtClaimValidator<Instant>("exp", java.util.Objects::nonNull)));
	}

	public JwtDecoder decoder() {
		return decoder;
	}

	public Jwt issue(UserResponse user) {
		Instant now = clock.instant();
		var claims = JwtClaimsSet.builder()
			.issuer(ISSUER)
			.claim("version", user.sessionVersion())
			.subject(user.getId().toString())
			.issuedAt(now)
			.expiresAt(now.plus(lifetime))
			.id(java.util.UUID.randomUUID().toString())
			.build();
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
	}

}
