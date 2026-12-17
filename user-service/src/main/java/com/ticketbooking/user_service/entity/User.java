package com.ticketbooking.user_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false, unique = true)
	private String username;

	private String googleSubject;

	public void setGoogleSubject(String subject) {
		googleSubject = subject;
	}

	@Column(nullable = false)
	private String password;

	@Column(nullable = false, unique = true)
	private String email;

	@Column(nullable = false)
	private String role;

	@CreationTimestamp
	@Column(updatable = false)
	private LocalDateTime createdAt;

	private boolean emailVerified;

	private boolean locked;

	public boolean isLocked() {
		return locked;
	}

	public void setLocked(boolean locked) {
		this.locked = locked;
	}

	private int sessionVersion;

	private String verificationHash;

	private Instant verificationUntil;

	private String resetHash;

	private Instant resetUntil;

	public boolean isEmailVerified() {
		return emailVerified;
	}

	public int getSessionVersion() {
		return sessionVersion;
	}

	public Instant getResetUntil() {
		return resetUntil;
	}

	public Instant getVerificationUntil() {
		return verificationUntil;
	}

	public void verificationLink(String hash, Instant until) {
		verificationHash = hash;
		verificationUntil = until;
	}

	public void resetLink(String hash, Instant until) {
		resetHash = hash;
		resetUntil = until;
	}

	public void verifyEmail() {
		emailVerified = true;
		verificationLink(null, null);
	}

	public void revokeSessions() {
		sessionVersion++;
		resetLink(null, null);
	}

	public User() {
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

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		if (this.email != null && !this.email.equalsIgnoreCase(email)) {
			googleSubject = null;
			emailVerified = false;
			verificationLink(null, null);
			revokeSessions();
		}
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
