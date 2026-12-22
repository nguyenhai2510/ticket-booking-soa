package com.ticketbooking.booking_service.service;

import com.ticketbooking.booking_service.dto.SepayWebhookRequest;
import com.ticketbooking.booking_service.dto.BookingResponse;
import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.entity.BookingStatus;
import com.ticketbooking.booking_service.repository.BookingRepository;
import com.ticketbooking.booking_service.saga.InventoryRequestMapper;
import com.ticketbooking.booking_service.exception.InvalidBookingRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class SepayPaymentService {
	private static final Pattern REFERENCE = Pattern.compile("(?<![A-Z0-9])EP([0-9A-F]{32})(?![A-Z0-9])");
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
			.withResolverStyle(java.time.format.ResolverStyle.STRICT);
	private static final ZoneId BANK_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final String SIMULATOR_BANK = "SIMULATOR";
	private static final String SIMULATOR_ACCOUNT = "EVENTPASS-DEMO";
	private final JdbcTemplate db;
	private final BookingRepository bookings;
	private final EventInventoryClient inventory;
	private final String apiKey;
	private final String account;
	private final String bank;
	private final TransactionTemplate transactions;
	private final boolean checkoutEnabled;
	private final boolean simulationEnabled;
	private final TicketService tickets;

	public SepayPaymentService(JdbcTemplate db, BookingRepository bookings, EventInventoryClient inventory,
			String apiKey, String account, String bank, boolean checkoutEnabled,
			PlatformTransactionManager transactionManager, TicketService tickets) {
		this(db, bookings, inventory, apiKey, account, bank, checkoutEnabled, transactionManager, tickets, false);
	}

	@Autowired
	public SepayPaymentService(JdbcTemplate db, BookingRepository bookings, EventInventoryClient inventory,
			@Value("${eventpass.sepay.api-key:}") String apiKey,
			@Value("${eventpass.sepay.account:}") String account,
			@Value("${eventpass.sepay.bank:}") String bank,
			@Value("${eventpass.checkout.enabled:false}") boolean checkoutEnabled,
			PlatformTransactionManager transactionManager, TicketService tickets, Environment environment,
			@Value("${eventpass.simulator.enabled:false}") String simulationRequested) {
		this(db, bookings, inventory, apiKey, account, bank, checkoutEnabled, transactionManager, tickets,
				"true".equals(simulationRequested) && Arrays.asList(environment.getActiveProfiles()).contains("payment-demo"));
	}

	private SepayPaymentService(JdbcTemplate db, BookingRepository bookings, EventInventoryClient inventory,
			String apiKey, String account, String bank, boolean checkoutEnabled,
			PlatformTransactionManager transactionManager, TicketService tickets, boolean simulationEnabled) {
		if (simulationEnabled && (checkoutEnabled || !apiKey.isBlank() || !account.isBlank() || !bank.isBlank())) {
			throw new IllegalStateException("The payment simulator requires blank SePay settings and disabled checkout");
		}
		this.db = db; this.bookings = bookings; this.inventory = inventory; this.apiKey = apiKey; this.account = account; this.bank = bank;
		this.checkoutEnabled = checkoutEnabled;
		this.simulationEnabled = simulationEnabled;
		this.tickets = tickets;
		this.transactions = new TransactionTemplate(transactionManager);
	}

	public void authenticate(String header) {
		if (simulationEnabled || apiKey.isBlank() || account.isBlank() || bank.isBlank())
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
		byte[] expected = ("Apikey " + apiKey).getBytes(StandardCharsets.UTF_8);
		byte[] actual = header == null ? new byte[0] : header.getBytes(StandardCharsets.UTF_8);
		if (!MessageDigest.isEqual(expected, actual)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
	}

	public static String reference(UUID id) { return "EP" + id.toString().replace("-", "").toUpperCase(java.util.Locale.ROOT); }

	public record PaymentInstructions(String bank, String account, BigDecimal amount, String content, String qrUrl, Instant expiresAt) {}

	boolean simulatorAvailable(String dataset) {
		return simulationEnabled && "DEMO".equals(dataset);
	}

	public PaymentInstructions instructions(BookingResponse booking) {
		boolean demo = simulatorAvailable(booking.getDataset());
		if (!demo && (!checkoutEnabled || apiKey.isBlank() || account.isBlank() || bank.isBlank()))
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
		if (booking.getStatus() != BookingStatus.RESERVED || booking.getReservedUntil() == null
				|| !Instant.now().isBefore(booking.getReservedUntil())) throw new ResponseStatusException(HttpStatus.CONFLICT);
		if (!"WAITING".equals(booking.getPaymentState())) throw new ResponseStatusException(HttpStatus.CONFLICT);
		var eventState = requireEventState(booking.getEventId());
		if (!"PUBLISHED".equals(eventState.publicationStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT);
		String content = reference(booking.getId());
		if (demo) return new PaymentInstructions(SIMULATOR_BANK, "", booking.getTotalAmount(), content, "",
				booking.getReservedUntil());
		String amount;
		try { amount = booking.getTotalAmount().toBigIntegerExact().toString(); }
		catch (ArithmeticException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT); }
		String url = org.springframework.web.util.UriComponentsBuilder.fromUriString("https://vietqr.app/img")
				.queryParam("acc", account).queryParam("bank", bank)
				.queryParam("amount", amount).queryParam("des", content).build().encode().toUriString();
		return new PaymentInstructions(bank, account, booking.getTotalAmount(), content, url, booking.getReservedUntil());
	}

	public void receive(SepayWebhookRequest request) {
		if (simulationEnabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
		Instant paymentTime = validateIncoming(request, false);
		// Commit the canonical webhook before calling Event. A process crash or a
		// lost remote response therefore leaves durable work for the scheduler.
		transactions.executeWithoutResult(tx -> persistIncoming(request, paymentTime));
		processPending(request.id());
	}

	private Instant validateIncoming(SepayWebhookRequest request, boolean simulated) {
		if (request == null || request.id() == null || (simulated ? request.id() >= 0 : request.id() <= 0)
				|| request.transferAmount() == null
				|| request.transferAmount().signum() < (simulated ? 0 : 1) || request.transferAmount().scale() > 2
				|| request.transferType() == null || request.transferType().length() > 16
				|| tooLong(request.gateway(), 128) || tooLong(request.accountNumber(), 128)
				|| tooLong(request.content(), 2048) || tooLong(request.code(), 128) || tooLong(request.referenceCode(), 128))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		try { return LocalDateTime.parse(request.transactionDate(), DATE).atZone(BANK_ZONE).toInstant(); }
		catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST); }
	}

	private void persistIncoming(SepayWebhookRequest request, Instant paymentTime) {
		UUID bookingId = extractReference(request.content(), request.code());
		db.update("""
				INSERT INTO sepay_transactions(provider_id, booking_id, transfer_amount, transfer_type, transaction_time, outcome, gateway, account_number, content, reference_code, extracted_code)
				VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?, ?, ?, ?) ON CONFLICT (provider_id) DO NOTHING
				""", request.id(), bookingId, request.transferAmount(), request.transferType(), java.sql.Timestamp.from(paymentTime),
				request.gateway(), request.accountNumber(), request.content(), request.referenceCode(), request.code());
	}

	public enum Scenario { SUCCESS, UNDERPAY, OVERPAY, WRONG_CONTENT, DUPLICATE, LATE }

	public record SimulationResult(String providerId, String outcome, String reason, BigDecimal amount, UUID bookingId) {}

	public SimulationResult receive(UUID bookingId, Scenario scenario) {
		if (!simulationEnabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		Scenario original = scenario == Scenario.DUPLICATE ? Scenario.SUCCESS : scenario;
		String identity = "eventpass-simulator:" + bookingId + ":" + original.name();
		// Reserve negative IDs for the simulator and keep them exact in existing JSON number consumers.
		long hash = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8)).getLeastSignificantBits();
		long providerId = -(hash & ((1L << 52) - 1)) - 1;

		transactions.executeWithoutResult(tx -> {
			var booking = bookings.findLockedById(bookingId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			if (!simulatorAvailable(booking.getDataset())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			if (hasSimulation(providerId, identity)) return;
			if (scenario == Scenario.DUPLICATE) throw new ResponseStatusException(HttpStatus.CONFLICT);

			Instant now = Instant.now();
			var deadline = booking.getReservedUntil();
			boolean reserved = booking.getStatus() == BookingStatus.RESERVED;
			if (scenario == Scenario.LATE) {
				boolean expired = booking.getStatus() == BookingStatus.CANCELLED
						&& "EXPIRED".equals(booking.getCancellationReason());
				if (deadline == null || now.isBefore(deadline) || !(reserved || expired))
					throw new ResponseStatusException(HttpStatus.CONFLICT);
			}
			else if (!reserved || deadline == null || !now.isBefore(deadline.truncatedTo(ChronoUnit.SECONDS))) {
				throw new ResponseStatusException(HttpStatus.CONFLICT);
			}

			BigDecimal total = booking.getTotalAmount();
			BigDecimal amount = switch (scenario) {
				case UNDERPAY -> total.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.DOWN);
				case OVERPAY -> total.add(BigDecimal.ONE);
				default -> total;
			};
			if ((scenario == Scenario.UNDERPAY && total.signum() == 0)
					|| amount.compareTo(new BigDecimal("9999999999999999.99")) > 0)
				throw new ResponseStatusException(HttpStatus.CONFLICT);
			String content = scenario == Scenario.WRONG_CONTENT ? "DEMO TRANSFER WITHOUT REFERENCE" : reference(bookingId);
			var request = new SepayWebhookRequest(providerId, SIMULATOR_BANK, DATE.format(now.atZone(BANK_ZONE)),
					SIMULATOR_ACCOUNT, null, content, "in", amount, identity);
			persistIncoming(request, validateIncoming(request, true));
			// Verify the canonical row even if another booking raced on the same provider ID.
			hasSimulation(providerId, identity);
		});
		processPending(providerId);
		return db.queryForObject("SELECT outcome, reason, transfer_amount FROM sepay_transactions WHERE provider_id=?",
				(rs, row) -> new SimulationResult(Long.toString(providerId), rs.getString("outcome"),
						rs.getString("reason"), rs.getBigDecimal("transfer_amount"), bookingId), providerId);
	}

	private boolean hasSimulation(long id, String identity) {
		var rows = db.queryForList("SELECT reference_code FROM sepay_transactions WHERE provider_id=?", String.class, id);
		if (rows.isEmpty()) return false;
		if (!identity.equals(rows.get(0))) throw new ResponseStatusException(HttpStatus.CONFLICT);
		return true;
	}

	@Scheduled(fixedDelayString = "${eventpass.sepay.recovery-interval-ms:30000}")
	public void recoverPending() {
		if (!simulationEnabled && (apiKey.isBlank() || account.isBlank() || bank.isBlank())) return;
		for (Long id : db.queryForList("""
				SELECT provider_id FROM sepay_transactions WHERE outcome IN ('PENDING', 'PENDING_ADMIN')
				AND (provider_id < 0) = ? ORDER BY recovery_attempted_at NULLS FIRST, received_at LIMIT 100
				""", Long.class, simulationEnabled)) {
			try {
				db.update("UPDATE sepay_transactions SET recovery_attempted_at=CURRENT_TIMESTAMP WHERE provider_id=? AND outcome IN ('PENDING', 'PENDING_ADMIN')", id);
				processPending(id);
			}
			catch (RuntimeException ex) {
				org.slf4j.LoggerFactory.getLogger(SepayPaymentService.class).warn("Payment {} remains pending: {}", id, ex.getMessage());
			}
		}
	}

	public void processPending(long id) {
		if ((id < 0) != simulationEnabled) return;
		transactions.executeWithoutResult(tx -> {
			var rows = db.queryForList("SELECT * FROM sepay_transactions WHERE provider_id=? FOR UPDATE", id);
			if (rows.isEmpty() || !("PENDING".equals(rows.get(0).get("outcome")) || "PENDING_ADMIN".equals(rows.get(0).get("outcome")))) return;
			var row = rows.get(0);
			boolean adminApproval = "PENDING_ADMIN".equals(row.get("outcome"));
			Instant paymentTime = ((java.sql.Timestamp) row.get("transaction_time")).toInstant();
			UUID bookingId = (UUID) row.get("booking_id");
			var request = new SepayWebhookRequest(id, (String) row.get("gateway"), null,
					(String) row.get("account_number"), (String) row.get("extracted_code"),
					(String) row.get("content"), (String) row.get("transfer_type"),
					(BigDecimal) row.get("transfer_amount"), (String) row.get("reference_code"));
			processLocked(request, bookingId, paymentTime, adminApproval, (UUID) row.get("approval_admin_id"), (String) row.get("approval_reason"));
		});
	}

	public void requestAdminApproval(long id, UUID adminId, String reason, UUID bookingId) {
		if ((id < 0) != simulationEnabled) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		transactions.executeWithoutResult(tx -> {
			if (id < 0) {
				var origins = db.queryForList("SELECT booking_id FROM sepay_transactions WHERE provider_id=? AND outcome='REVIEW'",
						UUID.class, id);
				if (origins.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT);
				UUID target = bookingId == null ? origins.get(0) : bookingId;
				if (target != null && bookings.findById(target).filter(booking -> simulatorAvailable(booking.getDataset())).isEmpty())
					throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
			int changed = db.update("UPDATE sepay_transactions SET outcome='PENDING_ADMIN', approval_admin_id=?, approval_reason=?, booking_id=COALESCE(?, booking_id) WHERE provider_id=? AND outcome='REVIEW'", adminId, reason, bookingId, id);
			if (changed != 1) throw new ResponseStatusException(HttpStatus.CONFLICT);
			db.update("INSERT INTO reconciliation_actions(provider_id, admin_id, action, reason) VALUES (?, ?, 'APPROVAL_REQUESTED', ?)", id, adminId, reason + (bookingId == null ? "" : " [booking=" + bookingId + "]"));
		});
		processPending(id);
	}

	private void finish(long id, String outcome, String reason, UUID adminId, String adminReason) {
		db.update("UPDATE sepay_transactions SET outcome=?, reason=? WHERE provider_id=?", outcome, reason, id);
		if (adminId != null) db.update("INSERT INTO reconciliation_actions(provider_id, admin_id, action, reason) VALUES (?, ?, ?, ?)",
				id, adminId, "MATCHED".equals(outcome) ? "APPROVED" : "APPROVAL_REJECTED",
				adminReason + (reason == null ? "" : " [" + reason + "]"));
	}

	private void processLocked(SepayWebhookRequest request, UUID bookingId, Instant paymentTime, boolean adminApproval, UUID adminId, String adminReason) {
		boolean simulated = request.id() < 0;
		String expectedAccount = simulated ? SIMULATOR_ACCOUNT : account;
		String expectedBank = simulated ? SIMULATOR_BANK : bank;
		String reason = null;
		if (!"in".equals(request.transferType())) reason = "NOT_INCOMING";
		else if (!expectedAccount.equals(request.accountNumber()) || !expectedBank.equalsIgnoreCase(request.gateway())) reason = "WRONG_ACCOUNT";
		else if (bookingId == null) reason = "INVALID_REFERENCE";
		else if (paymentTime.isAfter(Instant.now().plusSeconds(60))) reason = "FUTURE_PAYMENT";
		if (reason == null) {
			var booking = bookings.findLockedById(bookingId).orElse(null);
			if (booking == null) reason = "BOOKING_NOT_FOUND";
			else if (simulated && !simulatorAvailable(booking.getDataset())) reason = "WRONG_DATASET";
			else if (isPaymentAfterCancellation(booking.getEventId(), paymentTime)) reason = "EVENT_CANCELLED";
			else if (adminApproval ? booking.getTotalAmount().compareTo(request.transferAmount()) > 0 : booking.getTotalAmount().compareTo(request.transferAmount()) != 0) reason = "AMOUNT_MISMATCH";
			else if (!adminApproval && (booking.getReservedUntil() == null || paymentTime.isBefore(booking.getBookingTime().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)) || !paymentTime.isBefore(booking.getReservedUntil().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)))) reason = "OUTSIDE_RESERVATION";
			else if (booking.getStatus() == BookingStatus.CANCELLED && (booking.getReservedUntil() == null
					|| paymentTime.isBefore(booking.getBookingTime().truncatedTo(java.time.temporal.ChronoUnit.SECONDS))
					|| !paymentTime.isBefore(booking.getReservedUntil().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)))) reason = "OUTSIDE_RESERVATION";
			else if (booking.getStatus() == BookingStatus.CANCELLED && "EXPIRED".equals(booking.getCancellationReason())) {
				// The original hold remains released forever. A separate deterministic hold
				// makes retries safe and prevents an old release from releasing this hold.
				var retryHold = InventoryRequestMapper.fromBooking(booking);
				retryHold.setRecovery(true);
				retryHold.setBookingId(UUID.nameUUIDFromBytes(("eventpass-late-payment:" + bookingId).getBytes(StandardCharsets.UTF_8)));
				try { inventory.reserve(retryHold); }
				catch (InvalidBookingRequestException ex) {
					finish(request.id(), "REVIEW", "INVENTORY_UNAVAILABLE", adminId, adminReason);
					return;
				}
				catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE); }
				booking.setStatus(BookingStatus.CONFIRMED);
				bookings.save(booking);
				tickets.issueForPaidBooking(booking);
				finish(request.id(), "MATCHED", null, adminId, adminReason);
				return;
			}
			else if (booking.getStatus() != BookingStatus.RESERVED) reason = "BOOKING_NOT_RESERVED";
			else {
				EventInventoryClient.ReservationStatus hold;
				try { hold = inventory.status(bookingId); }
				catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE); }
				if (hold == null || !"RESERVED".equals(hold.state())) {
					finish(request.id(), "REVIEW", "INVENTORY_NOT_HELD", adminId, adminReason);
					return;
				}
				booking.setStatus(BookingStatus.CONFIRMED);
				bookings.save(booking);
				tickets.issueForPaidBooking(booking);
				finish(request.id(), "MATCHED", null, adminId, adminReason);
				return;
			}
		}
		finish(request.id(), "REVIEW", reason, adminId, adminReason);
	}

	private EventInventoryClient.EventState requireEventState(UUID id) {
		try {
			var state = inventory.eventState(id);
			if (state == null || state.publicationStatus() == null) throw new IllegalStateException();
			return state;
		} catch (RuntimeException ex) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Event status unavailable");
		}
	}

	private boolean isPaymentAfterCancellation(UUID id, Instant paymentTime) {
		var state = requireEventState(id);
		if (!"CANCELLED".equals(state.publicationStatus())) return !"PUBLISHED".equals(state.publicationStatus());
		// Bank timestamps have second precision; the cancellation second is ambiguous.
		return state.cancelledAt() == null || !paymentTime.isBefore(state.cancelledAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
	}

	private static UUID extractReference(String content, String code) {
		String text = ((content == null ? "" : content) + " " + (code == null ? "" : code)).toUpperCase(java.util.Locale.ROOT);
		var matcher = REFERENCE.matcher(text);
		String found = null;
		while (matcher.find()) { if (found != null && !found.equals(matcher.group(1))) return null; found = matcher.group(1); }
		if (found == null) return null;
		return UUID.fromString(found.substring(0, 8) + "-" + found.substring(8, 12) + "-" + found.substring(12, 16) + "-" + found.substring(16, 20) + "-" + found.substring(20));
	}

	private static boolean tooLong(String value, int limit) { return value != null && value.length() > limit; }
}
