package com.ticketbooking.user_service.service;

import com.ticketbooking.user_service.dto.CreateUserRequest;
import com.ticketbooking.user_service.dto.LoginRequest;
import com.ticketbooking.user_service.dto.RegisterRequest;
import com.ticketbooking.user_service.dto.UpdateUserRequest;
import com.ticketbooking.user_service.dto.UserResponse;
import com.ticketbooking.user_service.entity.User;
import com.ticketbooking.user_service.exception.DuplicateUserException;
import com.ticketbooking.user_service.exception.UserNotFoundException;
import com.ticketbooking.user_service.repository.UserRepository;

import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	private final UserRepository userRepository;

	private final PasswordEncoder passwordEncoder;

	private final AccountLinks links;

	private final AccessAudit audit;

	public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, AccountLinks links,
			AccessAudit audit) {
		this.audit = audit;
		this.links = links;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public UserResponse register(RegisterRequest request) {
		if (userRepository.existsByUsername(request.getUsername())) {
			throw new DuplicateUserException("Username da ton tai!");
		}
		if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
			throw new DuplicateUserException("Email da ton tai!");
		}

		User user = new User();
		user.setUsername(request.getUsername());
		user.setPassword(passwordEncoder.encode(request.getPassword()));
		user.setEmail(request.getEmail());
		user.setRole("USER");

		User savedUser = userRepository.save(user);
		if (!savedUser.isEmailVerified())
			links.sendVerification(savedUser);
		return new UserResponse(savedUser);
	}

	@Transactional
	public UserResponse createUser(CreateUserRequest request, UUID actor) {
		if (userRepository.existsByUsername(request.getUsername())) {
			throw new DuplicateUserException("Username da ton tai!");
		}
		if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
			throw new DuplicateUserException("Email da ton tai!");
		}

		User user = new User();
		user.setUsername(request.getUsername());
		user.setPassword(passwordEncoder.encode(request.getPassword()));
		user.setEmail(request.getEmail());
		user.setRole(request.getRole());

		User savedUser = userRepository.save(user);
		audit.record(actor, savedUser, null, null);
		if (!savedUser.isEmailVerified())
			links.sendVerification(savedUser);
		return new UserResponse(savedUser);
	}

	public List<UserResponse> getAllUsers() {
		return userRepository.findAll().stream().map(UserResponse::new).toList();
	}

	public UserResponse getUserById(UUID id) {
		User user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
		return new UserResponse(user);
	}

	@Transactional
	public UserResponse updateUser(UUID id, UpdateUserRequest request, UUID actor) {
		User user = userRepository.findLockedById(id).orElseThrow(() -> new UserNotFoundException(id));

		if (request.getUsername() != null && !request.getUsername().isBlank()
				&& !request.getUsername().equals(user.getUsername())) {
			if (userRepository.existsByUsername(request.getUsername())) {
				throw new DuplicateUserException("Username da ton tai!");
			}
			user.setUsername(request.getUsername());
		}

		if (request.getEmail() != null && !request.getEmail().isBlank()
				&& !request.getEmail().equalsIgnoreCase(user.getEmail())) {
			if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
				throw new DuplicateUserException("Email da ton tai!");
			}
			user.setEmail(request.getEmail());
			links.sendVerification(user);
		}

		String oldRole = user.getRole();
		boolean oldLocked = user.isLocked();
		if (request.getLocked() != null)
			user.setLocked(request.getLocked());
		if (request.getRole() != null && !request.getRole().isBlank()) {
			user.setRole(request.getRole());
		}
		if (!oldRole.equals(user.getRole()) || oldLocked != user.isLocked()) {
			if (actor.equals(id))
				throw new IllegalArgumentException("Không thể tự khóa hoặc đổi quyền của mình.");
			user.revokeSessions();
			audit.record(actor, user, oldRole, oldLocked);
		}

		User savedUser = userRepository.save(user);
		return new UserResponse(savedUser);
	}

	@Transactional
	public void deleteUser(UUID id) {
		if (!userRepository.existsById(id)) {
			throw new UserNotFoundException(id);
		}
		userRepository.deleteById(id);
	}

	public UserResponse login(LoginRequest request) {
		User user = userRepository.findByUsername(request.getUsername().strip())
			.or(() -> userRepository.findByEmailIgnoreCase(request.getUsername().strip()))
			.orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException(
					"Thông tin đăng nhập không đúng."));

		if (user.isLocked() || "{disabled}".equals(user.getPassword())
				|| !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
			throw new org.springframework.security.authentication.BadCredentialsException(
					"Thông tin đăng nhập không đúng.");
		}

		return new UserResponse(user);
	}

}
