package com.ticketbooking.user_service;

import com.ticketbooking.user_service.dto.LoginRequest;
import com.ticketbooking.user_service.entity.User;
import com.ticketbooking.user_service.repository.UserRepository;
import com.ticketbooking.user_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserLoginTests {

	@Test
	void loginWithEmailChecksPassword() {
		UserRepository repository = mock(UserRepository.class);
		PasswordEncoder encoder = mock(PasswordEncoder.class);
		User user = new User();
		user.setUsername("alice");
		user.setEmail("alice@example.com");
		user.setPassword("hash");
		LoginRequest request = new LoginRequest();
		request.setUsername("alice@example.com");
		request.setPassword("password");
		when(repository.findByUsername(request.getUsername())).thenReturn(Optional.empty());
		when(repository.findByEmailIgnoreCase(request.getUsername())).thenReturn(Optional.of(user));
		when(encoder.matches("password", "hash")).thenReturn(true);

		UserService service = new UserService(repository, encoder,
				mock(com.ticketbooking.user_service.service.AccountLinks.class),
				mock(com.ticketbooking.user_service.service.AccessAudit.class));
		assertEquals("alice", service.login(request).getUsername());
		request.setPassword("wrong");
		assertThrows(RuntimeException.class, () -> service.login(request));
	}

}
