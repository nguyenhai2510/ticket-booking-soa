package com.ticketbooking.booking_service.controller;

import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bookings/reconciliation")
public class ReconciliationController {

	private final UserServiceClient users;
	private final JdbcTemplate db;
	private final SepayPaymentService payments;

	public ReconciliationController(UserServiceClient users, JdbcTemplate db, SepayPaymentService payments) {
		this.users = users;
		this.db = db;
		this.payments = payments;
	}

	private java.util.UUID admin(String authorization) {
		if (authorization == null || authorization.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		var user = users.currentUser(authorization);
		if (user == null || user.getId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		if (!"ADMIN".equals(user.getRole())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		return user.getId();
	}

	@GetMapping
	public List<Map<String, Object>> list(@RequestHeader(value="Authorization", required=false) String authorization) {
		admin(authorization);
		return db.queryForList("SELECT provider_id, booking_id, transfer_amount, transfer_type, transaction_time, gateway, account_number, content, reference_code, extracted_code, outcome, reason, received_at FROM sepay_transactions WHERE outcome IN ('REVIEW', 'PENDING_ADMIN') ORDER BY received_at DESC LIMIT 200");
	}

	public record Resolution(String reason, java.util.UUID bookingId) {}

	@GetMapping("/{providerId}/actions")
	public List<Map<String, Object>> actions(@RequestHeader(value="Authorization", required=false) String authorization,
			@PathVariable long providerId) {
		admin(authorization);
		return db.queryForList("SELECT admin_id, action, reason, created_at FROM reconciliation_actions WHERE provider_id=? ORDER BY id", providerId);
	}

	@PostMapping("/{providerId}/approve")
	public Map<String, Object> approve(@RequestHeader(value="Authorization", required=false) String authorization,
			@PathVariable long providerId, @RequestBody Resolution resolution) {
		var adminId = admin(authorization);
		String reason = resolution == null ? null : resolution.reason();
		if (reason == null || reason.isBlank() || reason.length() > 900) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		payments.requestAdminApproval(providerId, adminId, reason.trim(), resolution.bookingId());
		return db.queryForMap("SELECT provider_id, booking_id, outcome, reason FROM sepay_transactions WHERE provider_id=?", providerId);
	}

	@PostMapping("/{providerId}/resolve-externally")
	@Transactional
	public void resolveExternally(@RequestHeader(value="Authorization", required=false) String authorization,
			@PathVariable long providerId, @RequestBody Resolution resolution) {
		var adminId = admin(authorization);
		String reason = resolution == null ? null : resolution.reason();
		if (reason == null || reason.isBlank() || reason.length() > 1000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		int changed = db.update("UPDATE sepay_transactions SET outcome='RESOLVED_EXTERNALLY' WHERE provider_id=? AND outcome='REVIEW'", providerId);
		if (changed != 1) throw new ResponseStatusException(HttpStatus.CONFLICT);
		db.update("INSERT INTO reconciliation_actions(provider_id, admin_id, action, reason) VALUES (?, ?, 'RESOLVED_EXTERNALLY', ?)", providerId, adminId, reason.trim());
	}
}
