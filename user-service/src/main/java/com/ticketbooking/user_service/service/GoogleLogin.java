package com.ticketbooking.user_service.service;

import com.ticketbooking.user_service.dto.UserResponse;
import com.ticketbooking.user_service.entity.User;
import com.ticketbooking.user_service.exception.DuplicateUserException;
import com.ticketbooking.user_service.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service
public class GoogleLogin {

	private final UserRepository users;

	private final String clientId;

	private final AccountLinks links;

	private final JwtDecoder decoder;

	public GoogleLogin(UserRepository users, AccountLinks links,
			@Value("${eventpass.google.client-id:}") String clientId,
			@Value("${eventpass.google.jwks:https://www.googleapis.com/oauth2/v3/certs}") String jwks) {
		this.users = users;
		this.links = links;
		this.clientId = clientId;
		var verifier = NimbusJwtDecoder.withJwkSetUri(jwks).build();
		verifier.setJwtValidator(new JwtTimestampValidator(Duration.ZERO));
		this.decoder = verifier;
	}

	@org.springframework.transaction.annotation.Transactional
	public UserResponse login(String credential) {
		if (clientId.isBlank())
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
		Jwt jwt;
		try {
			jwt = decoder.decode(credential);
		}
		catch (JwtException | IllegalArgumentException ex) {
			throw invalid();
		}
		String subject = jwt.getSubject();
		String email = jwt.getClaimAsString("email");
		String issuer = jwt.getClaimAsString("iss");
		if (!("accounts.google.com".equals(issuer) || "https://accounts.google.com".equals(issuer))
				|| !List.of(clientId).equals(jwt.getAudience()) || jwt.getExpiresAt() == null || subject == null
				|| subject.isBlank() || subject.length() > 255 || !Boolean.TRUE.equals(jwt.getClaim("email_verified"))
				|| email == null || email.length() > 255 || !email.matches("[^@\\s]+@[^@\\s]+"))
			throw invalid();
		var account = users.findByGoogleSubject(subject);
		if (account.isPresent()) {
			User existing = account.get();
			if (existing.isLocked() || !existing.getEmail().equalsIgnoreCase(email))
				throw invalid();
			return new UserResponse(existing);
		}
		if (users.existsByEmailIgnoreCase(email))
			throw new DuplicateUserException("Email đã có tài khoản. Hãy đăng nhập bằng mật khẩu.");
		User user = new User();
		user.setUsername("google-" + UUID.randomUUID());
		user.setPassword("{disabled}");
		user.setRole("USER");
		user.setGoogleSubject(subject);
		user.setEmail(email);
		if (email.toLowerCase(Locale.ROOT).endsWith("@gmail.com")
				|| org.springframework.util.StringUtils.hasText(jwt.getClaimAsString("hd")))
			user.verifyEmail();
		else
			links.sendVerification(user);
		return new UserResponse(users.saveAndFlush(user));
	}

	private BadCredentialsException invalid() {
		return new BadCredentialsException("Invalid Google credential");
	}

}
