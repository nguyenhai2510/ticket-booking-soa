package com.ticketbooking.booking_service.service;

import com.ticketbooking.booking_service.entity.Booking;
import com.ticketbooking.booking_service.entity.BookingStatus;
import com.ticketbooking.booking_service.repository.BookingRepository;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TicketService {
	public record TicketView(UUID id, UUID ticketCategoryId, int ordinal, Instant issuedAt) {}
	private record TicketData(UUID id, UUID categoryId, String secret) {}
	private final JdbcTemplate db;
	private final BookingRepository bookings;
	private final TransactionTemplate transactions;
	private final SecureRandom random = new SecureRandom();
	private final String webhookKey;

	public TicketService(JdbcTemplate db, BookingRepository bookings, PlatformTransactionManager manager,
			@Value("${eventpass.sepay.api-key:}") String webhookKey) {
		this.db = db; this.bookings = bookings; this.transactions = new TransactionTemplate(manager); this.webhookKey = webhookKey;
	}

	// Caller owns the locked booking and commits tickets with payment confirmation.
	public void issueForPaidBooking(Booking booking) {
		if (!TransactionSynchronizationManager.isActualTransactionActive() || booking.getStatus() != BookingStatus.CONFIRMED)
			throw new IllegalStateException("Ticket issuance requires a confirmed booking transaction");
		for (var item : booking.getItems()) {
			for (int ordinal = 1; ordinal <= item.getQuantity(); ordinal++) {
				byte[] secret = new byte[32]; random.nextBytes(secret);
				try { db.update("""
						INSERT INTO issued_tickets(id, booking_id, booking_item_id, ticket_category_id, ordinal, qr_secret)
						VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (booking_item_id, ordinal) DO NOTHING
						""", UUID.randomUUID(), booking.getId(), item.getId(), item.getTicketCategoryId(), ordinal,
						Base64.getUrlEncoder().withoutPadding().encodeToString(secret)); }
				catch (org.springframework.dao.DataAccessException ex) { throw new IllegalStateException("Ticket issuance failed"); }
			}
		}
		if (booking.getContactEmail() != null && !booking.getContactEmail().isBlank()) {
			db.update("INSERT INTO ticket_email_outbox(booking_id) VALUES (?) ON CONFLICT (booking_id) DO NOTHING", booking.getId());
		}
	}

	public void recoverPaidBooking(UUID id) {
		transactions.executeWithoutResult(tx -> {
			var booking = bookings.findLockedById(id).orElse(null);
			if (booking == null || booking.getStatus() != BookingStatus.CONFIRMED) return;
			Boolean matched = db.queryForObject("SELECT EXISTS (SELECT 1 FROM sepay_transactions WHERE booking_id=? AND outcome='MATCHED')", Boolean.class, id);
			if (Boolean.TRUE.equals(matched)) issueForPaidBooking(booking);
		});
	}

	@Scheduled(fixedDelayString = "${eventpass.tickets.recovery-interval-ms:30000}")
	public void recoverMissing() {
		if (webhookKey.isBlank()) return;
		List<UUID> ids = db.queryForList("""
				SELECT b.id FROM bookings b WHERE b.status='CONFIRMED'
				AND EXISTS (SELECT 1 FROM sepay_transactions p WHERE p.booking_id=b.id AND p.outcome='MATCHED')
				AND EXISTS (SELECT 1 FROM booking_items i WHERE i.booking_id=b.id
				 AND (SELECT count(*) FROM issued_tickets t WHERE t.booking_item_id=i.id) < i.quantity)
				ORDER BY b.ticket_recovery_attempted_at NULLS FIRST, b.booking_time LIMIT 100
				""", UUID.class);
		for (UUID id : ids) {
			try {
				db.update("UPDATE bookings SET ticket_recovery_attempted_at=CURRENT_TIMESTAMP WHERE id=? AND status='CONFIRMED'", id);
				recoverPaidBooking(id);
			}
			catch (RuntimeException ex) { org.slf4j.LoggerFactory.getLogger(TicketService.class).warn("Cannot recover tickets for booking {}", id); }
		}
	}

	public List<TicketView> list(UUID bookingId) {
		return db.query("""
				SELECT t.id, t.ticket_category_id, t.ordinal, t.issued_at FROM issued_tickets t
				JOIN bookings b ON b.id=t.booking_id WHERE t.booking_id=? AND b.status='CONFIRMED'
				ORDER BY t.booking_item_id, t.ordinal
				""", (rs, row) -> new TicketView(rs.getObject("id", UUID.class), rs.getObject("ticket_category_id", UUID.class),
				rs.getInt("ordinal"), rs.getTimestamp("issued_at").toInstant()), bookingId);
	}

	private TicketData ticket(UUID bookingId, UUID ticketId) {
		var rows = db.query("""
				SELECT t.id, t.ticket_category_id, t.qr_secret FROM issued_tickets t JOIN bookings b ON b.id=t.booking_id
				WHERE t.booking_id=? AND t.id=? AND b.status='CONFIRMED'
				""", (rs, row) -> new TicketData(rs.getObject("id", UUID.class), rs.getObject("ticket_category_id", UUID.class), rs.getString("qr_secret")), bookingId, ticketId);
		if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		return rows.get(0);
	}

	private BufferedImage image(TicketData ticket) {
		try {
			var matrix = new QRCodeWriter().encode("EVENTPASS:T1:" + ticket.secret(), BarcodeFormat.QR_CODE, 480, 480,
					Map.of(EncodeHintType.MARGIN, 4, EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M));
			var image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
			for (int y = 0; y < matrix.getHeight(); y++) for (int x = 0; x < matrix.getWidth(); x++)
				image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xffffff);
			return image;
		} catch (Exception ex) { throw new IllegalStateException("Could not render ticket QR", ex); }
	}

	public byte[] png(UUID bookingId, UUID ticketId) {
		try (var out = new ByteArrayOutputStream()) {
			ImageIO.write(image(ticket(bookingId, ticketId)), "PNG", out);
			return out.toByteArray();
		} catch (java.io.IOException ex) { throw new IllegalStateException("Could not render ticket image", ex); }
	}

	public byte[] pdf(UUID bookingId, UUID ticketId) {
		TicketData ticket = ticket(bookingId, ticketId);
		try (var document = new PDDocument(); var out = new ByteArrayOutputStream()) {
			var page = new PDPage(); document.addPage(page);
			var qr = LosslessFactory.createFromImage(document, image(ticket));
			try (var content = new PDPageContentStream(document, page)) {
				content.beginText(); content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 20);
				content.newLineAtOffset(72, 710); content.showText("EVENTPASS - TICKET"); content.endText();
				content.drawImage(qr, 120, 320, 340, 340);
				content.beginText(); content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
				content.newLineAtOffset(72, 275); content.showText("Ticket: " + ticket.id());
				content.newLineAtOffset(0, -18); content.showText("Keep your QR private."); content.endText();
			}
			document.save(out); return out.toByteArray();
		} catch (java.io.IOException ex) { throw new IllegalStateException("Could not render ticket PDF", ex); }
	}
}
