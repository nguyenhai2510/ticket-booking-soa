package com.ticketbooking.user_service.service;

import com.ticketbooking.user_service.entity.User;
import com.ticketbooking.user_service.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AccountLinks {

	private static final Duration VERIFY_TTL = Duration.ofHours(24);

	private static final Duration RESET_TTL = Duration.ofMinutes(30);

	private final SecureRandom random = new SecureRandom();

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final ApplicationEventPublisher events;

	public AccountLinks(UserRepository users, PasswordEncoder encoder, ApplicationEventPublisher events) {
		this.users = users;
		this.encoder = encoder;
		this.events = events;
	}

	public record Mail(String email, String subject, String path, String token, long minutes) {
		@Override
		public String toString() {
			return "Account mail";
		}
	}

	private String token() {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

	private String hash(String token) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private boolean recentlySent(Instant until, Duration lifetime) {
		return until != null && until.minus(lifetime).plusSeconds(60).isAfter(Instant.now());
	}

	public void resend(UUID id) {
		sendVerification(users.findLockedById(id).orElseThrow());
	}

	public void sendVerification(User user) {
		if (user.isEmailVerified() || recentlySent(user.getVerificationUntil(), VERIFY_TTL))
			return;
		String token = token();
		user.verificationLink(hash(token), Instant.now().plus(VERIFY_TTL));
		events.publishEvent(
				new Mail(user.getEmail(), "Xác minh email EventPass", "verify-email", token, VERIFY_TTL.toMinutes()));
	}

	public void forgot(String email) {
		users.findLockedByEmailIgnoreCase(email).ifPresent(user -> {
			if (recentlySent(user.getResetUntil(), RESET_TTL))
				return;
			String token = token();
			user.resetLink(hash(token), Instant.now().plus(RESET_TTL));
			events.publishEvent(new Mail(user.getEmail(), "Đặt lại mật khẩu EventPass", "reset-password", token,
					RESET_TTL.toMinutes()));
		});
	}

	private IllegalArgumentException invalidLink() {
		return new IllegalArgumentException("Liên kết không hợp lệ hoặc đã hết hạn.");
	}

	public void verify(String token) {
		User user = users.findByVerificationHash(hash(token)).orElseThrow(this::invalidLink);
		if (!Instant.now().isBefore(user.getVerificationUntil()))
			throw invalidLink();
		user.verifyEmail();
	}

	public void reset(String token, String password) {
		User user = users.findByResetHash(hash(token)).orElseThrow(this::invalidLink);
		if (!Instant.now().isBefore(user.getResetUntil()))
			throw invalidLink();
		replacePassword(user, password);
	}

	public void change(UUID id, String currentPassword, String password) {
		User user = users.findLockedById(id).orElseThrow();
		if (!encoder.matches(currentPassword, user.getPassword())) {
			throw new IllegalArgumentException("Mật khẩu hiện tại không đúng.");
		}
		replacePassword(user, password);
	}

	private void replacePassword(User user, String password) {
		if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new IllegalArgumentException("Mật khẩu vượt quá 72 byte.");
		}
		user.setPassword(encoder.encode(password));
		user.revokeSessions();
	}

}
