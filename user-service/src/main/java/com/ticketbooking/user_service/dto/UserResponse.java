package com.ticketbooking.user_service.dto;

import com.ticketbooking.user_service.entity.User;

import java.time.LocalDateTime;
import java.util.UUID;

public class UserResponse {

	private final boolean emailVerified;

	private final boolean locked;

	public boolean isLocked() {
		return locked;
	}

	private final int sessionVersion;

	public boolean isEmailVerified() {
		return emailVerified;
	}

	public int sessionVersion() {
		return sessionVersion;
	}

	private UUID id;

	private String username;

	private String email;

	private String role;

	private LocalDateTime createdAt;

	public UserResponse(User user) {
		this.locked = user.isLocked();
		this.emailVerified = user.isEmailVerified();
		this.sessionVersion = user.getSessionVersion();
		this.id = user.getId();
		this.username = user.getUsername();
		this.email = user.getEmail();
		this.role = user.getRole();
		this.createdAt = user.getCreatedAt();
	}

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getRole() {
		return role;
	}

	public void setRole(String role) {
		this.role = role;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

}
