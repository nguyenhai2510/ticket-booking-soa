package com.ticketbooking.booking_service.service;

import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TicketEmailService {
    private final JdbcTemplate db;
    private final JavaMailSender sender;
    private final TransactionTemplate transactions;
    private final boolean enabled;
    private final String from;
    private final String webUrl;

    public TicketEmailService(JdbcTemplate db, JavaMailSender sender, PlatformTransactionManager manager,
            @Value("${eventpass.ticket-mail.enabled:false}") boolean enabled,
            @Value("${eventpass.mail.from:no-reply@eventpass.test}") String from,
            @Value("${eventpass.web-url:http://localhost:5173}") String webUrl) {
        this.db = db;
        this.sender = sender;
        this.transactions = new TransactionTemplate(manager);
        this.enabled = enabled;
        this.from = from;
        this.webUrl = webUrl.replaceAll("/+$", "");
    }

    @Scheduled(fixedDelayString = "${eventpass.ticket-mail.interval-ms:30000}")
    public void deliverPending() {
        if (!enabled) return;
        for (UUID id : db.queryForList("SELECT booking_id FROM ticket_email_outbox WHERE state='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP ORDER BY next_attempt_at LIMIT 50", UUID.class)) {
            try { deliverOne(id); }
            catch (RuntimeException ex) { LoggerFactory.getLogger(getClass()).warn("Ticket mail processing failed ({})", ex.getClass().getSimpleName()); }
        }
    }

    public void deliverOne(UUID id) {
        transactions.executeWithoutResult(tx -> {
            var rows = db.queryForList("""
                SELECT b.contact_email FROM ticket_email_outbox o JOIN bookings b ON b.id=o.booking_id
                WHERE o.booking_id=? AND o.state='PENDING' AND o.next_attempt_at<=CURRENT_TIMESTAMP
                  AND b.status='CONFIRMED' FOR UPDATE OF o SKIP LOCKED
                """, id);
            if (rows.isEmpty()) return;
            var mail = new SimpleMailMessage();
            mail.setFrom(from);
            mail.setTo((String) rows.get(0).get("contact_email"));
            mail.setSubject("EventPass - Xác nhận vé của bạn");
            mail.setText("Thanh toán đã được xác nhận. Đăng nhập vào tài khoản mua vé để xem và tải vé:\n\n"
                    + webUrl + "/bookings/" + id + "/success\n\nVui lòng giữ mã QR vé riêng tư.");
            try {
                sender.send(mail);
                db.update("UPDATE ticket_email_outbox SET state='SENT', attempts=attempts+1, sent_at=CURRENT_TIMESTAMP WHERE booking_id=?", id);
            } catch (org.springframework.mail.MailException ex) {
                db.update("UPDATE ticket_email_outbox SET attempts=attempts+1, next_attempt_at=CURRENT_TIMESTAMP + interval '5 minutes' WHERE booking_id=?", id);
                LoggerFactory.getLogger(getClass()).warn("Ticket email delivery failed ({})", ex.getClass().getSimpleName());
            }
        });
    }

    public void requestResend(UUID id, UUID adminId) {
        int updated = db.update("""
            INSERT INTO ticket_email_outbox(booking_id, requested_by, requested_at)
            SELECT b.id, ?, CURRENT_TIMESTAMP FROM bookings b
            WHERE b.id=? AND b.status='CONFIRMED' AND b.contact_email IS NOT NULL AND b.contact_email<>''
              AND EXISTS (SELECT 1 FROM issued_tickets t WHERE t.booking_id=b.id)
            ON CONFLICT (booking_id) DO UPDATE SET state='PENDING', next_attempt_at=CURRENT_TIMESTAMP,
              requested_by=EXCLUDED.requested_by, requested_at=EXCLUDED.requested_at
            """, adminId, id);
        if (updated != 1) throw new ResponseStatusException(HttpStatus.CONFLICT);
    }
}
