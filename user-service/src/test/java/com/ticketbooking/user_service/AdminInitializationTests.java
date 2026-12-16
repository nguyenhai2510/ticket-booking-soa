package com.ticketbooking.user_service;

import com.ticketbooking.user_service.config.DataInitializer;
import com.ticketbooking.user_service.entity.User;
import com.ticketbooking.user_service.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminInitializationTests {

	@Test
	void partialConfigurationFailsWithoutWriting() {
		UserRepository repository = mock(UserRepository.class);
		DataInitializer initializer = new DataInitializer(repository, mock(PasswordEncoder.class));
		ReflectionTestUtils.setField(initializer, "adminUsername", "admin");
		ReflectionTestUtils.setField(initializer, "adminEmail", "");
		ReflectionTestUtils.setField(initializer, "adminPassword", "");
		org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, initializer::run);
		verifyNoInteractions(repository);
	}

	@Test
	void missingConfigurationDoesNotCreateAdmin() throws Exception {
		UserRepository repository = mock(UserRepository.class);
		DataInitializer initializer = new DataInitializer(repository, mock(PasswordEncoder.class));
		ReflectionTestUtils.setField(initializer, "adminUsername", "");
		ReflectionTestUtils.setField(initializer, "adminEmail", "");
		ReflectionTestUtils.setField(initializer, "adminPassword", "");
		initializer.run();
		verify(repository, never()).save(any(User.class));
	}

	@Test
	void configuredAdminUsesEncodedPassword() throws Exception {
		UserRepository repository = mock(UserRepository.class);
		PasswordEncoder encoder = mock(PasswordEncoder.class);
		when(encoder.encode("example-password")).thenReturn("encoded");
		DataInitializer initializer = new DataInitializer(repository, encoder);
		ReflectionTestUtils.setField(initializer, "adminUsername", "administrator");
		ReflectionTestUtils.setField(initializer, "adminEmail", "admin@example.test");
		ReflectionTestUtils.setField(initializer, "adminPassword", "example-password");
		initializer.run();
		verify(repository).save(argThat(user -> {
			assertEquals("ADMIN", user.getRole());
			assertEquals("encoded", user.getPassword());
			return true;
		}));
	}

}
