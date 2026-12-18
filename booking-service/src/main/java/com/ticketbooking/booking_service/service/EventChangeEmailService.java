package com.ticketbooking.booking_service.service;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class EventChangeEmailService {
	private final EventInventoryClient events;
	private final JdbcTemplate db;
	private final JavaMailSender sender;
	private final TransactionTemplate transactions;
	private final boolean enabled;
	private final String from;

	public EventChangeEmailService(EventInventoryClient events, JdbcTemplate db, JavaMailSender sender,
			PlatformTransactionManager manager, @Value("${eventpass.ticket-mail.enabled:false}") boolean enabled,
			@Value("${eventpass.mail.from:no-reply@eventpass.test}") String from) {
		this.events = events; this.db = db; this.sender = sender; this.transactions = new TransactionTemplate(manager);
		this.enabled = enabled; this.from = from;
	}

	@Scheduled(fixedDelayString = "${eventpass.event-change.interval-ms:30000}")
	public void synchronize() {
		try {
			var changes = events.pendingChanges();
			if (changes == null) return;
			for (var change : changes) {
				accept(change);
				events.acknowledgeChange(change.id());
			}
		} catch (RuntimeException ex) {
			LoggerFactory.getLogger(getClass()).warn("Event change synchronization will retry ({})", ex.getClass().getSimpleName());
		}
	}

	public void accept(EventInventoryClient.Change change) {
		transactions.executeWithoutResult(tx -> {
			int inserted = db.update("INSERT INTO event_change_receipts(change_id,event_id) VALUES (?,?) ON CONFLICT DO NOTHING", change.id(), change.eventId());
			if (inserted == 0) return;
			String subject = "EventPass - " + ("CANCELLED".equals(change.kind()) ? "Sự kiện đã hủy" : "Thay đổi sự kiện");
			String message = "Sự kiện: " + change.title() + "\n"
					+ ("CANCELLED".equals(change.kind()) ? "Sự kiện đã được ban tổ chức hủy.\n" :
						"Bắt đầu: " + change.oldDate() + " → " + change.newDate() + "\nKết thúc: " + change.oldEnd() + " → " + change.newEnd() + "\nĐịa điểm: " + change.oldLocation() + " → " + change.newLocation() + "\nBản đồ: " + change.newMapUrl() + "\n")
					+ "Lý do: " + change.reason() + "\nVui lòng liên hệ ban tổ chức nếu cần hỗ trợ.";
			db.update("""
				INSERT INTO event_change_email_outbox(change_id,booking_id,recipient,subject,body)
				SELECT ?,id,contact_email,?,? FROM bookings
				WHERE event_id=? AND status IN ('PENDING','RESERVED','CONFIRMED') AND contact_email IS NOT NULL AND contact_email<>''
				ON CONFLICT DO NOTHING
				""", change.id(), subject, message, change.eventId());
		});
	}

	@Scheduled(fixedDelayString = "${eventpass.event-change.interval-ms:30000}")
	public void deliverPending() {
		if (!enabled) return;
		var rows = db.queryForList("SELECT change_id,booking_id FROM event_change_email_outbox WHERE state='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP ORDER BY next_attempt_at LIMIT 100");
		for (var row : rows) {
			try { deliverOne((UUID) row.get("change_id"), (UUID) row.get("booking_id")); }
			catch (RuntimeException ex) { LoggerFactory.getLogger(getClass()).warn("Event mail processing failed ({})", ex.getClass().getSimpleName()); }
		}
	}

	public void deliverOne(UUID change, UUID booking) {
		transactions.executeWithoutResult(tx -> {
			var rows = db.queryForList("SELECT recipient,subject,body FROM event_change_email_outbox WHERE change_id=? AND booking_id=? AND state='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP FOR UPDATE SKIP LOCKED", change, booking);
			if (rows.isEmpty()) return;
			var mail = new SimpleMailMessage();
			mail.setFrom(from); mail.setTo((String) rows.get(0).get("recipient"));
			mail.setSubject((String) rows.get(0).get("subject")); mail.setText((String) rows.get(0).get("body"));
			try {
				sender.send(mail);
				db.update("UPDATE event_change_email_outbox SET state='SENT',attempts=attempts+1,sent_at=CURRENT_TIMESTAMP WHERE change_id=? AND booking_id=?", change, booking);
			} catch (org.springframework.mail.MailException ex) {
				db.update("UPDATE event_change_email_outbox SET attempts=attempts+1,next_attempt_at=CURRENT_TIMESTAMP+interval '5 minutes' WHERE change_id=? AND booking_id=?", change, booking);
			}
		});
	}
}
