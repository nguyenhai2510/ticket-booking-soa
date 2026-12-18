package com.ticketbooking.booking_service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.service.EventChangeEmailService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {"eventpass.event-change.interval-ms=3600000"})
class EventChangeEmailIntegrationTests {
	@Autowired EventChangeEmailService changes;
	@Autowired JdbcTemplate db;
	@Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
	@MockitoBean EventInventoryClient events;
	@MockitoBean JavaMailSender sender;
	private final UUID event = UUID.randomUUID(), change = UUID.randomUUID(), booking = UUID.randomUUID();

	@AfterEach void cleanup() {
		db.update("DELETE FROM event_change_email_outbox WHERE change_id=?", change);
		db.update("DELETE FROM event_change_receipts WHERE change_id=?", change);
		db.update("DELETE FROM bookings WHERE id=?", booking);
	}

	@Test void lostAcknowledgementDoesNotDuplicateAndFailedMailRetries() {
		db.update("INSERT INTO bookings(id,user_id,event_id,total_amount,status,booking_time,contact_email) VALUES (?,?,?,10000,'CONFIRMED',CURRENT_TIMESTAMP,'buyer@example.test')", booking, UUID.randomUUID(), event);
		var notice = new EventInventoryClient.Change(change, event, "UPDATED", "New hall", "Concert", LocalDateTime.parse("2030-01-01T19:00:00"), LocalDateTime.parse("2030-01-02T19:00:00"), null, LocalDateTime.parse("2030-01-02T22:00:00"), "Old", "New", null, "https://example.test");
		when(events.pendingChanges()).thenReturn(List.of(notice));
		doThrow(new RuntimeException("lost ack")).doNothing().when(events).acknowledgeChange(change);
		changes.synchronize();
		changes.synchronize();
		assertEquals(1, db.queryForObject("SELECT count(*) FROM event_change_receipts WHERE change_id=?", Integer.class, change));
		assertEquals(1, db.queryForObject("SELECT count(*) FROM event_change_email_outbox WHERE change_id=?", Integer.class, change));
		doThrow(new MailSendException("offline")).doNothing().when(sender).send(any(SimpleMailMessage.class));
		changes.deliverOne(change, booking);
		assertEquals("PENDING", db.queryForObject("SELECT state FROM event_change_email_outbox WHERE change_id=?", String.class, change));
		db.update("UPDATE event_change_email_outbox SET next_attempt_at=CURRENT_TIMESTAMP WHERE change_id=?", change);
		changes.deliverOne(change, booking);
		changes.deliverOne(change, booking);
		assertEquals("SENT", db.queryForObject("SELECT state FROM event_change_email_outbox WHERE change_id=?", String.class, change));
		assertEquals(2, db.queryForObject("SELECT attempts FROM event_change_email_outbox WHERE change_id=?", Integer.class, change));
		verify(sender, times(2)).send(any(SimpleMailMessage.class));
	}

	@Test void cancellationNoticeArrivesAtLocalSmtp() throws Exception {
		db.update("INSERT INTO bookings(id,user_id,event_id,total_amount,status,booking_time,contact_email) VALUES (?,?,?,10000,'CONFIRMED',CURRENT_TIMESTAMP,'buyer@example.test')", booking, UUID.randomUUID(), event);
		var smtp = new com.icegreen.greenmail.util.GreenMail(new com.icegreen.greenmail.util.ServerSetup(0, "127.0.0.1", "smtp"));
		smtp.start();
		try {
			var realSender = new org.springframework.mail.javamail.JavaMailSenderImpl(); realSender.setHost("127.0.0.1"); realSender.setPort(smtp.getSmtp().getPort());
			var service = new EventChangeEmailService(events, db, realSender, transactionManager, true, "no-reply@example.test");
			service.accept(new EventInventoryClient.Change(change, event, "CANCELLED", "Weather", "Concert", null, null, null, null, "Old", "Old", null, null));
			service.deliverOne(change, booking);
			assertTrue(smtp.waitForIncomingEmail(5000, 1));
			assertTrue(smtp.getReceivedMessages()[0].getSubject().contains("hủy"));
			assertTrue(smtp.getReceivedMessages()[0].getContent().toString().contains("Weather"));
		} finally { smtp.stop(); }
	}

	@Test
	@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "EVENTPASS_RUN_CROSS_SERVICE_TEST", matches = "true")
	void pullsAndAcknowledgesRealEventServiceOverHttp() {
		var eventDb = new JdbcTemplate(new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:postgresql://localhost:55432/db_event", "postgres", "123456"));
		var http = new org.springframework.web.client.RestTemplate();
		var headers = new org.springframework.http.HttpHeaders(); headers.set("X-Inventory-Key", "test-inventory-key-12345678901234567890");
		try {
			eventDb.update("INSERT INTO events(id,title,location,event_date,version,max_tickets_per_order,publication_status) VALUES (?, 'Cross test', 'Old', '2030-01-01', 0, 10, 'PUBLISHED')", event);
			eventDb.update("INSERT INTO event_changes(id,event_id,actor_id,kind,reason,event_title,old_event_date,new_event_date,old_location,new_location) VALUES (?,?,?,'UPDATED','Test','Cross test','2030-01-01','2030-01-02','Old','New')", change, event, UUID.randomUUID());
			db.update("INSERT INTO bookings(id,user_id,event_id,total_amount,status,booking_time,contact_email) VALUES (?,?,?,10000,'CONFIRMED',CURRENT_TIMESTAMP,'buyer@example.test')", booking, UUID.randomUUID(), event);
			when(events.pendingChanges()).thenAnswer(invocation -> {
				var response = http.exchange("http://localhost:8082/api/inventory/changes", org.springframework.http.HttpMethod.GET, new org.springframework.http.HttpEntity<Void>(headers), EventInventoryClient.Change[].class);
				return java.util.Arrays.stream(java.util.Objects.requireNonNull(response.getBody())).filter(c -> c.id().equals(change)).toList();
			});
			doAnswer(invocation -> { http.postForEntity("http://localhost:8082/api/inventory/changes/" + change + "/ack", new org.springframework.http.HttpEntity<Void>(headers), Void.class); return null; }).when(events).acknowledgeChange(change);
			changes.synchronize();
			changes.synchronize();
			assertNotNull(eventDb.queryForObject("SELECT delivered_at FROM event_changes WHERE id=?", java.sql.Timestamp.class, change));
			assertEquals(1, db.queryForObject("SELECT count(*) FROM event_change_email_outbox WHERE change_id=?", Integer.class, change));
			changes.deliverOne(change, booking);
			verify(sender, times(1)).send(any(SimpleMailMessage.class));
		} finally {
			eventDb.update("DELETE FROM event_changes WHERE event_id=?", event);
			eventDb.update("DELETE FROM events WHERE id=?", event);
		}
	}
}
