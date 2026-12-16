package com.ticketbooking.user_service.config;

import com.ticketbooking.user_service.entity.User;
import com.ticketbooking.user_service.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

@Component
public class DataInitializer implements CommandLineRunner {

	private final UserRepository userRepository;

	private final PasswordEncoder passwordEncoder;

	@Value("${eventpass.admin.username:}")
	private String adminUsername;

	@Value("${eventpass.admin.email:}")
	private String adminEmail;

	@Value("${eventpass.admin.password:}")
	private String adminPassword;

	public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	public void run(String... args) throws Exception {
		if (adminUsername.isBlank() && adminEmail.isBlank() && adminPassword.isBlank()) {
			return;
		}
		if (adminUsername.isBlank() || adminEmail.isBlank() || adminPassword.isBlank()) {
			throw new IllegalStateException("Incomplete EVENTPASS_ADMIN configuration");
		}
		if (!userRepository.existsByUsername(adminUsername)) {
			if (userRepository.existsByEmailIgnoreCase(adminEmail)) {
				throw new IllegalStateException("Bootstrap email already belongs to an account");
			}
			User admin = new User();
			admin.setUsername(adminUsername);
			admin.setEmail(adminEmail);
			admin.setPassword(passwordEncoder.encode(adminPassword));
			admin.setRole("ADMIN");
			userRepository.save(admin);
		}
	}

}
