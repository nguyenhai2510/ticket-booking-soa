package com.ticketbooking.booking_service.controller;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.entity.BookingStatus;
import com.ticketbooking.booking_service.repository.BookingRepository;
import com.ticketbooking.booking_service.saga.InventoryRequestMapper;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/bookings/admin")
public class AdminOperationsController {

	private final UserServiceClient users;

	private final JdbcTemplate db;

	private final NamedParameterJdbcTemplate named;

	private final BookingRepository bookings;

	private final EventInventoryClient inventory;

	private final SepayPaymentService payments;

	public AdminOperationsController(UserServiceClient users, JdbcTemplate db, BookingRepository bookings,
			EventInventoryClient inventory, SepayPaymentService payments) {
		this.users = users;
		this.db = db;
		this.named = new NamedParameterJdbcTemplate(db);
		this.bookings = bookings;
		this.inventory = inventory;
		this.payments = payments;
	}

	private UUID admin(String authorization) {
		if (authorization == null || authorization.isBlank())
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		var user = users.currentUser(authorization);
		if (user == null || user.getId() == null)
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		if (!"ADMIN".equals(user.getRole()))
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		return user.getId();
	}

	public record Page(List<Map<String, Object>> items, int page, boolean hasNext) {
	}

	public record SimulationRequest(
			@NotBlank @Pattern(regexp = "(?i)[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}") String bookingId,
			@NotBlank @Pattern(regexp = "SUCCESS|UNDERPAY|OVERPAY|WRONG_CONTENT|DUPLICATE|LATE") String scenario) {
	}

	@PostMapping("/payment-simulator")
	public ResponseEntity<SepayPaymentService.SimulationResult> simulatePayment(
			@RequestHeader(value = "Authorization", required = false) String authorization,
			@Valid @RequestBody(required = false) SimulationRequest request) {
		admin(authorization);
		if (request == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
				payments.receive(UUID.fromString(request.bookingId()), SepayPaymentService.Scenario.valueOf(request.scenario())));
	}

	/** Initial revenue summary: a confirmed booking contributes once, even when
	 * more than one matched transaction is associated with it. */
	@GetMapping("/reports/revenue-summary")
	public ResponseEntity<Map<String, Object>> revenueSummary(
			@RequestHeader(value = "Authorization", required = false) String authorization,
			@RequestParam(defaultValue = "REAL") String dataset,
			@RequestParam(required = false) UUID eventId) {
		admin(authorization);
		if (!java.util.Set.of("REAL", "DEMO", "ACCEPTANCE").contains(dataset))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid dataset");
		var params = new MapSqlParameterSource().addValue("dataset", dataset)
			.addValue("event", eventId == null ? "" : eventId.toString());
		var result = named.queryForMap("""
				SELECT count(*) AS paid_orders, COALESCE(sum(b.total_amount), 0) AS revenue,
				       count(DISTINCT b.user_id) AS customers,
				       COALESCE(sum((SELECT count(*) FROM issued_tickets t WHERE t.booking_id=b.id)), 0) AS issued_tickets
				FROM bookings b
				WHERE b.status='CONFIRMED' AND b.dataset=:dataset
				  AND (:event='' OR CAST(b.event_id AS text)=:event)
				  AND EXISTS (SELECT 1 FROM sepay_transactions p WHERE p.booking_id=b.id
				              AND p.transfer_type='in' AND p.outcome='MATCHED')
				""", params);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
	}

	private ResponseEntity<Page> page(String sql, String search, String status, UUID eventId, int page, int size) {
		if (page < 0 || page > 100000 || size < 1 || size > 100 || search.length() > 200 || status.length() > 32)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		var params = new MapSqlParameterSource()
			.addValue("query", "%" + search.trim().toLowerCase(java.util.Locale.ROOT) + "%")
			.addValue("status", status)
			.addValue("event", eventId == null ? "" : eventId.toString())
			.addValue("limit", size + 1)
			.addValue("offset", (long) page * size);
		var rows = named.queryForList(sql, params);
		boolean more = rows.size() > size;
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(new Page(more ? rows.subList(0, size) : rows, page, more));
	}

	@GetMapping("/orders")
	public ResponseEntity<Page> orders(@RequestHeader(value = "Authorization", required = false) String authorization,
			@RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "") String status,
			@RequestParam(required = false) UUID eventId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "25") int size) {
		admin(authorization);
		return page(
				"""
						SELECT b.id,b.user_id,b.event_id,b.dataset,b.status,b.total_amount,b.booking_time,b.reserved_until,
						       b.contact_name,b.contact_email,b.contact_phone,
						       (SELECT count(*) FROM issued_tickets t WHERE t.booking_id=b.id) AS ticket_count
						FROM bookings b WHERE (:status='' OR b.status=:status) AND (:event='' OR CAST(b.event_id AS text)=:event)
						AND (LOWER(CAST(b.id AS text)) LIKE :query OR LOWER(COALESCE(b.contact_email,'')) LIKE :query
						 OR LOWER(COALESCE(b.contact_name,'')) LIKE :query OR COALESCE(b.contact_phone,'') LIKE :query)
						ORDER BY b.booking_time DESC,b.id DESC LIMIT :limit OFFSET :offset
						""",
				search, status, eventId, page, size);
	}

	@GetMapping("/tickets")
	public ResponseEntity<Page> tickets(@RequestHeader(value = "Authorization", required = false) String authorization,
			@RequestParam(defaultValue = "") String search, @RequestParam(required = false) UUID eventId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
		admin(authorization);
		return page(
				"""
						SELECT t.id,t.booking_id,t.ticket_category_id,t.ordinal,t.issued_at,b.event_id,b.dataset,b.contact_name,b.contact_email
						FROM issued_tickets t JOIN bookings b ON b.id=t.booking_id
						WHERE (:event='' OR CAST(b.event_id AS text)=:event) AND (:status='')
						AND (LOWER(CAST(t.id AS text)) LIKE :query OR LOWER(CAST(t.booking_id AS text)) LIKE :query
						 OR LOWER(COALESCE(b.contact_email,'')) LIKE :query OR LOWER(COALESCE(b.contact_name,'')) LIKE :query)
						ORDER BY t.issued_at DESC,t.id DESC LIMIT :limit OFFSET :offset
						""",
				search, "", eventId, page, size);
	}

	@GetMapping("/transactions")
	public ResponseEntity<Page> transactions(
			@RequestHeader(value = "Authorization", required = false) String authorization,
			@RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "") String status,
			@RequestParam(required = false) UUID eventId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "25") int size) {
		admin(authorization);
		return page(
				"""
				SELECT CAST(p.provider_id AS text) AS provider_id,p.booking_id,CAST(p.transfer_amount AS text) AS transfer_amount,p.transfer_type,p.transaction_time,p.outcome,p.reason,
						       p.gateway,p.reference_code,p.content,p.received_at,b.event_id,b.dataset,b.contact_email
						FROM sepay_transactions p LEFT JOIN bookings b ON b.id=p.booking_id
						WHERE (:status='' OR p.outcome=:status) AND (:event='' OR CAST(b.event_id AS text)=:event)
						AND (CAST(p.provider_id AS text) LIKE :query OR LOWER(COALESCE(CAST(p.booking_id AS text),'')) LIKE :query
						 OR LOWER(COALESCE(p.reference_code,'')) LIKE :query OR LOWER(COALESCE(p.content,'')) LIKE :query
						 OR LOWER(COALESCE(b.contact_email,'')) LIKE :query)
						ORDER BY p.received_at DESC,p.provider_id DESC LIMIT :limit OFFSET :offset
						""",
				search, status, eventId, page, size);
	}

	public record CancelRequest(boolean confirmed, String reason) {
	}

	@PostMapping("/orders/{id}/cancel")
	@Transactional
	public void cancel(@RequestHeader(value = "Authorization", required = false) String authorization,
			@PathVariable UUID id, @RequestBody CancelRequest request) {
		UUID actor = admin(authorization);
		if (request == null || !request.confirmed() || request.reason() == null || request.reason().isBlank()
				|| request.reason().length() > 1000)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		var booking = bookings.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.RESERVED)
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending bookings may be cancelled");
		Boolean unresolved = db.queryForObject(
				"SELECT EXISTS (SELECT 1 FROM sepay_transactions WHERE booking_id=? AND transfer_type='in' AND outcome IN ('PENDING','PENDING_ADMIN','REVIEW'))",
				Boolean.class, id);
		if (Boolean.TRUE.equals(unresolved))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Resolve pending payments before cancelling");
		// Abandon is idempotent and writes a tombstone if the reserve call is still in
		// flight.
		inventory.abandon(InventoryRequestMapper.fromBooking(booking));
		booking.setStatus(BookingStatus.CANCELLED);
		booking.setCancellationReason("ADMIN_CANCELLED");
		bookings.save(booking);
		db.update("INSERT INTO booking_admin_actions(booking_id,admin_id,action,reason) VALUES (?,?,'CANCELLED',?)", id,
				actor, request.reason().trim());
	}

	@GetMapping("/orders/{id}/actions")
	public ResponseEntity<List<Map<String, Object>>> actions(
			@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id) {
		admin(authorization);
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(db.queryForList(
					"SELECT admin_id,action,reason,created_at FROM booking_admin_actions WHERE booking_id=? ORDER BY id DESC",
					id));
	}

}
