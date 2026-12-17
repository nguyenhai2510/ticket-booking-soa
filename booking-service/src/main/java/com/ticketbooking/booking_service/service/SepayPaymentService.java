package com.ticketbooking.booking_service.service;

import com.ticketbooking.booking_service.dto.SepayWebhookRequest;
import com.ticketbooking.booking_service.dto.BookingResponse;
import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.entity.BookingStatus;
import com.ticketbooking.booking_service.repository.BookingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class SepayPaymentService {
	private static final Pattern REFERENCE = Pattern.compile("(?<![A-Z0-9])EP([0-9A-F]{32})(?![A-Z0-9])");
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
			.withResolverStyle(java.time.format.ResolverStyle.STRICT);
	private static final ZoneId BANK_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private final JdbcTemplate db;
	private final BookingRepository bookings;
	private final EventInventoryClient inventory;
	private final String apiKey;
	private final String account;
	private final String bank;

	public SepayPaymentService(JdbcTemplate db, BookingRepository bookings, EventInventoryClient inventory,
			@Value("${eventpass.sepay.api-key:}") String apiKey,
			@Value("${eventpass.sepay.account:}") String account,
			@Value("${eventpass.sepay.bank:}") String bank) {
		this.db = db; this.bookings = bookings; this.inventory = inventory; this.apiKey = apiKey; this.account = account; this.bank = bank;
	}

	public void authenticate(String header) {
		if (apiKey.isBlank() || account.isBlank() || bank.isBlank())
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
		byte[] expected = ("Apikey " + apiKey).getBytes(StandardCharsets.UTF_8);
		byte[] actual = header == null ? new byte[0] : header.getBytes(StandardCharsets.UTF_8);
		if (!MessageDigest.isEqual(expected, actual)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
	}

	public static String reference(UUID id) { return "EP" + id.toString().replace("-", "").toUpperCase(java.util.Locale.ROOT); }

	public record PaymentInstructions(String bank, String account, BigDecimal amount, String content, String qrUrl, Instant expiresAt) {}

	public PaymentInstructions instructions(BookingResponse booking) {
		if (apiKey.isBlank() || account.isBlank() || bank.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
		if (booking.getStatus() != BookingStatus.RESERVED || booking.getReservedUntil() == null
				|| !Instant.now().isBefore(booking.getReservedUntil())) throw new ResponseStatusException(HttpStatus.CONFLICT);
		String content = reference(booking.getId());
		String amount;
		try { amount = booking.getTotalAmount().toBigIntegerExact().toString(); }
		catch (ArithmeticException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT); }
		String url = org.springframework.web.util.UriComponentsBuilder.fromUriString("https://vietqr.app/img")
				.queryParam("acc", account).queryParam("bank", bank)
				.queryParam("amount", amount).queryParam("des", content).build().encode().toUriString();
		return new PaymentInstructions(bank, account, booking.getTotalAmount(), content, url, booking.getReservedUntil());
	}

	@Transactional
	public void receive(SepayWebhookRequest request) {
		if (request == null || request.id() == null || request.id() <= 0 || request.transferAmount() == null
				|| request.transferAmount().signum() <= 0 || request.transferAmount().scale() > 2
				|| request.transferType() == null || request.transferType().length() > 16
				|| tooLong(request.gateway(), 128) || tooLong(request.accountNumber(), 128)
				|| tooLong(request.content(), 2048) || tooLong(request.code(), 128) || tooLong(request.referenceCode(), 128))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		Instant paymentTime;
		try { paymentTime = LocalDateTime.parse(request.transactionDate(), DATE).atZone(BANK_ZONE).toInstant(); }
		catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST); }
		UUID bookingId = extractReference(request.content(), request.code());
		int inserted = db.update("""
				INSERT INTO sepay_transactions(provider_id, booking_id, transfer_amount, transfer_type, transaction_time, outcome, gateway, account_number, content, reference_code, extracted_code)
				VALUES (?, ?, ?, ?, ?, 'REVIEW', ?, ?, ?, ?, ?) ON CONFLICT (provider_id) DO NOTHING
				""", request.id(), bookingId, request.transferAmount(), request.transferType(), java.sql.Timestamp.from(paymentTime),
				request.gateway(), request.accountNumber(), request.content(), request.referenceCode(), request.code());
		if (inserted == 0) return;
		String reason = null;
		if (!"in".equals(request.transferType())) reason = "NOT_INCOMING";
		else if (!account.equals(request.accountNumber()) || !bank.equalsIgnoreCase(request.gateway())) reason = "WRONG_ACCOUNT";
		else if (bookingId == null) reason = "INVALID_REFERENCE";
		else if (paymentTime.isAfter(Instant.now().plusSeconds(60))) reason = "FUTURE_PAYMENT";
		if (reason == null) {
			var booking = bookings.findLockedById(bookingId).orElse(null);
			if (booking == null) reason = "BOOKING_NOT_FOUND";
			else if (booking.getTotalAmount().compareTo(request.transferAmount()) != 0) reason = "AMOUNT_MISMATCH";
			else if (booking.getStatus() != BookingStatus.RESERVED || booking.getReservedUntil() == null) reason = "BOOKING_NOT_RESERVED";
			else if (paymentTime.isBefore(booking.getBookingTime().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)) || !paymentTime.isBefore(booking.getReservedUntil().truncatedTo(java.time.temporal.ChronoUnit.SECONDS))
					|| !Instant.now().isBefore(booking.getReservedUntil())) reason = "OUTSIDE_RESERVATION";
			else {
				EventInventoryClient.ReservationStatus hold;
				try { hold = inventory.status(bookingId); }
				catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE); }
				if (hold == null || !"RESERVED".equals(hold.state())) {
					db.update("UPDATE sepay_transactions SET reason='INVENTORY_NOT_HELD' WHERE provider_id=?", request.id());
					return;
				}
				if (!Instant.now().isBefore(booking.getReservedUntil())) {
					db.update("UPDATE sepay_transactions SET reason='OUTSIDE_RESERVATION' WHERE provider_id=?", request.id());
					return;
				}
				booking.setStatus(BookingStatus.CONFIRMED);
				bookings.save(booking);
				db.update("UPDATE sepay_transactions SET outcome='MATCHED' WHERE provider_id=?", request.id());
				return;
			}
		}
		db.update("UPDATE sepay_transactions SET reason=? WHERE provider_id=?", reason, request.id());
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
