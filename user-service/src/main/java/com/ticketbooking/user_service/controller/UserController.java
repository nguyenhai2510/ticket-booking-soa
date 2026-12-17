package com.ticketbooking.user_service.controller;

import com.ticketbooking.user_service.config.SessionTokens;
import java.security.Principal;
import com.ticketbooking.user_service.service.GoogleLogin;
import java.time.Instant;
import com.ticketbooking.user_service.dto.CreateUserRequest;
import com.ticketbooking.user_service.dto.LoginRequest;
import com.ticketbooking.user_service.dto.RegisterRequest;
import com.ticketbooking.user_service.dto.UpdateUserRequest;
import com.ticketbooking.user_service.dto.UserResponse;
import com.ticketbooking.user_service.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {

	private final UserService userService;

	private final SessionTokens tokens;

	private final GoogleLogin google;

	private final com.ticketbooking.user_service.service.AccessAudit audit;

	@GetMapping("/{id}/access-history")
	public java.util.List<java.util.Map<String, Object>> history(@PathVariable UUID id) {
		return audit.history(id);
	}

	public UserController(UserService userService, SessionTokens tokens, GoogleLogin google,
			com.ticketbooking.user_service.service.AccessAudit audit) {
		this.audit = audit;
		this.google = google;
		this.tokens = tokens;
		this.userService = userService;
	}

	@GetMapping
	public ResponseEntity<List<UserResponse>> getAllUsers() {
		return ResponseEntity.ok(userService.getAllUsers());
	}

	@GetMapping("/{id}")
	public ResponseEntity<UserResponse> getUser(@PathVariable UUID id) {
		UserResponse response = userService.getUserById(id);
		return ResponseEntity.ok(response);
	}

	@PostMapping("/register")
	public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
		UserResponse response = userService.register(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@PostMapping
	public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request, Principal principal) {
		UserResponse response = userService.createUser(request, UUID.fromString(principal.getName()));
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@PutMapping("/{id}")
	public ResponseEntity<UserResponse> updateUser(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request,
			Principal principal) {
		UserResponse response = userService.updateUser(id, request, UUID.fromString(principal.getName()));
		return ResponseEntity.ok(response);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteUser(@PathVariable UUID id) {
		userService.deleteUser(id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
		return session(userService.login(request));
	}

	public record GoogleRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(
			max = 8192) String credential) {
	}

	@PostMapping("/google")
	public ResponseEntity<LoginResponse> google(@Valid @RequestBody GoogleRequest request) {
		return session(google.login(request.credential()));
	}

	private ResponseEntity<LoginResponse> session(UserResponse response) {
		var jwt = tokens.issue(response);
		return ResponseEntity.ok()
			.cacheControl(org.springframework.http.CacheControl.noStore())
			.body(new LoginResponse(response.getId(), response.getUsername(), response.getEmail(), response.getRole(),
					jwt.getTokenValue(), jwt.getExpiresAt()));
	}

	public record LoginResponse(UUID id, String username, String email, String role, String token, Instant expiresAt) {
	}

	@GetMapping("/me")
	public UserResponse me(Principal principal) {
		return userService.getUserById(UUID.fromString(principal.getName()));
	}

}
