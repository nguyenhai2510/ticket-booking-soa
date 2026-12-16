package com.ticketbooking.user_service;

import com.ticketbooking.user_service.dto.LoginRequest;
import com.ticketbooking.user_service.dto.RegisterRequest;
import com.ticketbooking.user_service.exception.DuplicateUserException;
import com.ticketbooking.user_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AccountIntegrationTests {

	@Autowired
	UserService users;

	@Test
	void legacyUsernameAndCaseInsensitiveEmailIdentifySameAccount() {
		String name = UUID.randomUUID().toString();
		RegisterRequest registration = new RegisterRequest();
		registration.setUsername(name);
		registration.setEmail(name + "@example.test");
		registration.setPassword("test-password");
		var saved = users.register(registration);
		LoginRequest login = new LoginRequest();
		login.setPassword(registration.getPassword());
		login.setUsername(name);
		assertEquals(saved.getId(), users.login(login).getId());
		login.setUsername(name + "@EXAMPLE.TEST");
		assertEquals(saved.getId(), users.login(login).getId());
		registration.setUsername("another-" + name);
		registration.setEmail(login.getUsername());
		assertThrows(DuplicateUserException.class, () -> users.register(registration));
	}

}
