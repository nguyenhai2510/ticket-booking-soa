package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.EventServiceClient;
import com.ticketbooking.booking_service.dto.SepayWebhookRequest;
import com.ticketbooking.booking_service.saga.BookingSagaOrchestrator;
import com.ticketbooking.booking_service.saga.SagaBookingStore;
import com.ticketbooking.booking_service.service.BookingValidationService.ValidatedLine;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import com.ticketbooking.booking_service.service.BookingQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

@SpringBootTest(properties = { "eventpass.sepay.api-key=test-key", "eventpass.sepay.account=123456",
		"eventpass.sepay.bank=VPBank", "eventpass.checkout.enabled=true",
		"eventpass.sepay.recovery-interval-ms=3600000" })
class SepayIntegrationTests {

	@Autowired
	SagaBookingStore store;

	@Autowired
	BookingSagaOrchestrator saga;

	@Autowired
	SepayPaymentService payments;

	@Autowired
	BookingQueryService query;

	@Autowired
	JdbcTemplate db;

	@Autowired
	com.ticketbooking.booking_service.repository.BookingRepository bookingRepository;

	@Autowired
	org.springframework.transaction.PlatformTransactionManager transactionManager;

	@org.springframework.test.context.bean.override.mockito.MockitoSpyBean
	com.ticketbooking.booking_service.service.TicketService ticketService;

	@Autowired
	WebApplicationContext context;

	@MockitoBean
	EventServiceClient events;

	@MockitoBean
	EventInventoryClient inventory;

	@MockitoBean
	com.ticketbooking.booking_service.client.UserServiceClient users;

	@MockitoBean
	org.springframework.mail.javamail.JavaMailSender mailSender;

	@Autowired
	com.ticketbooking.booking_service.service.TicketEmailService ticketEmail;

	private MockMvc mvc;

	private final UUID buyer = UUID.randomUUID();

	private final List<Long> transactionIds = new ArrayList<>();

	private long nextId = Math.abs(UUID.randomUUID().getMostSignificantBits() % 1000000000000L) + 1;

	@BeforeEach
	void setup() {
		mvc = MockMvcBuilders.webAppContextSetup(context).build();
		when(inventory.status(any())).thenReturn(new EventInventoryClient.ReservationStatus("RESERVED", Instant.now()));
		when(inventory.eventState(any())).thenReturn(new EventInventoryClient.EventState("PUBLISHED", null));
	}

	@Test
	void cancellationStopsCheckoutAndRoutesLaterTransferToReview() throws Exception {
		UUID order = booking();
		var owner = new com.ticketbooking.booking_service.client.dto.UserDto();
		owner.setId(buyer);
		owner.setRole("CUSTOMER");
		when(users.currentUser("Bearer owner")).thenReturn(owner);
		when(inventory.eventState(any()))
			.thenReturn(new EventInventoryClient.EventState("CANCELLED", Instant.now().minusSeconds(10)));
		mvc.perform(get("/api/bookings/" + order + "/payment-info").header("Authorization", "Bearer owner"))
			.andExpect(status().isConflict());
		var transfer = payload(id(), order, "10000", "in", "123456");
		payments.receive(transfer);
		assertEquals("REVIEW", outcome(transfer.id()));
		assertEquals("EVENT_CANCELLED", db.queryForObject("SELECT reason FROM sepay_transactions WHERE provider_id=?",
				String.class, transfer.id()));
		assertEquals("RESERVED", state(order));
		assertEquals(0,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, order));
	}

	@Test
	void paymentBeforeCancellationCanStillBeConfirmed() {
		UUID order = booking();
		when(inventory.eventState(any()))
			.thenReturn(new EventInventoryClient.EventState("CANCELLED", Instant.now().plusSeconds(10)));
		var transfer = payload(id(), order, "10000", "in", "123456");
		payments.receive(transfer);
		assertEquals("MATCHED", outcome(transfer.id()));
		assertEquals("CONFIRMED", state(order));
	}

	@AfterEach
	void clean() {
		db.update("DELETE FROM booking_admin_actions WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)",
				buyer);
		transactionIds.forEach(id -> {
			db.update("DELETE FROM reconciliation_actions WHERE provider_id=?", id);
			db.update("DELETE FROM sepay_transactions WHERE provider_id=?", id);
		});
		db.update("DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE user_id=?)", buyer);
		db.update("DELETE FROM bookings WHERE user_id=?", buyer);
	}

	@RepeatedTest(5)
	void adminCancellationAndWebhookCannotBothWin() throws Exception {
		UUID order = booking();
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		var transfer = payload(id(), order, "10000", "in", "123456");
		var start = new CountDownLatch(1);
		var pool = Executors.newFixedThreadPool(2);
		try {
			var cancel = pool.submit(() -> {
				start.await();
				return mvc
					.perform(post("/api/bookings/admin/orders/" + order + "/cancel")
						.header("Authorization", "Bearer admin")
						.contentType("application/json")
						.content("{\"confirmed\":true,\"reason\":\"Requested\"}"))
					.andReturn()
					.getResponse()
					.getStatus();
			});
			var payment = pool.submit(() -> {
				start.await();
				payments.receive(transfer);
				return null;
			});
			start.countDown();
			int result = cancel.get(30, TimeUnit.SECONDS);
			payment.get(30, TimeUnit.SECONDS);
			assertTrue(result == 200 || result == 409);
			assertEquals(result == 200 ? "CANCELLED" : "CONFIRMED", state(order));
			assertEquals(result == 200 ? "REVIEW" : "MATCHED", outcome(transfer.id()));
			assertEquals(result == 200 ? 0 : 1,
					db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, order));
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void authenticatedWebhookMatchesOnceAndRejectsUnauthorized() throws Exception {
		UUID order = booking();
		long id = id();
		String json = json(id, order, 10000, "in", "123456");
		mvc.perform(post("/api/webhooks/sepay").contentType("application/json").content(json))
			.andExpect(status().isUnauthorized());
		assertEquals("RESERVED", state(order));
		mvc.perform(post("/api/webhooks/sepay").header("Authorization", "Apikey test-key")
			.contentType("application/json")
			.content(json)).andExpect(status().isCreated());
		mvc.perform(post("/api/webhooks/sepay").header("Authorization", "Apikey test-key")
			.contentType("application/json")
			.content(json)).andExpect(status().isCreated());
		assertEquals("CONFIRMED", state(order));
		assertEquals("MATCHED", outcome(id));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM sepay_transactions WHERE provider_id=?", Integer.class, id));
		long second = id();
		payments.receive(payload(second, order, "10000", "in", "123456"));
		assertEquals("REVIEW", outcome(second));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, order));
	}

	@Test
	void ticketEmailFailureRetryAndAdminResendDoNotDuplicateTickets() throws Exception {
		UUID event = UUID.randomUUID(), category = UUID.randomUUID();
		var order = store.createPending(buyer, event, new BigDecimal("10000"),
				List.of(new ValidatedLine(category, 1, new BigDecimal("10000"))), "Buyer", "buyer@example.test",
				"0000000000");
		UUID bookingId = order.getId();
		store.markReserved(bookingId);
		var payment = payload(id(), bookingId, "10000", "in", "123456");
		payments.receive(payment);
		payments.receive(payment);
		assertEquals(1, db.queryForObject("SELECT count(*) FROM ticket_email_outbox WHERE booking_id=?", Integer.class,
				bookingId));
		org.mockito.Mockito.doThrow(new org.springframework.mail.MailSendException("offline"))
			.doNothing()
			.when(mailSender)
			.send(any(org.springframework.mail.SimpleMailMessage.class));
		ticketEmail.deliverOne(bookingId);
		assertEquals("CONFIRMED", state(bookingId));
		assertEquals("PENDING",
				db.queryForObject("SELECT state FROM ticket_email_outbox WHERE booking_id=?", String.class, bookingId));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, bookingId));
		db.update("UPDATE ticket_email_outbox SET next_attempt_at=CURRENT_TIMESTAMP WHERE booking_id=?", bookingId);
		ticketEmail.deliverOne(bookingId);
		assertEquals("SENT",
				db.queryForObject("SELECT state FROM ticket_email_outbox WHERE booking_id=?", String.class, bookingId));
		var captured = org.mockito.ArgumentCaptor.forClass(org.springframework.mail.SimpleMailMessage.class);
		org.mockito.Mockito.verify(mailSender, org.mockito.Mockito.times(2)).send(captured.capture());
		assertEquals("buyer@example.test", captured.getValue().getTo()[0]);
		assertTrue(captured.getValue().getText().contains("/bookings/" + bookingId + "/success"));
		assertFalse(captured.getValue().getText().contains("EVENTPASS:T1:"));
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		var user = new com.ticketbooking.booking_service.client.dto.UserDto();
		user.setId(buyer);
		user.setRole("USER");
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		when(users.currentUser("Bearer user")).thenReturn(user);
		String path = "/api/bookings/" + bookingId + "/ticket-email/resend";
		mvc.perform(post(path)).andExpect(status().isUnauthorized());
		mvc.perform(post(path).header("Authorization", "Bearer user")).andExpect(status().isForbidden());
		mvc.perform(post(path).header("Authorization", "Bearer admin")).andExpect(status().isAccepted());
		assertEquals(admin.getId(), db.queryForObject("SELECT requested_by FROM ticket_email_outbox WHERE booking_id=?",
				UUID.class, bookingId));
		ticketEmail.deliverOne(bookingId);
		assertEquals("SENT",
				db.queryForObject("SELECT state FROM ticket_email_outbox WHERE booking_id=?", String.class, bookingId));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, bookingId));
	}

	@Test
	void competingEmailWorkersSendOnlyOnce() throws Exception {
		var order = store.createPending(buyer, UUID.randomUUID(), new BigDecimal("10000"),
				List.of(new ValidatedLine(UUID.randomUUID(), 1, new BigDecimal("10000"))), "Buyer",
				"buyer@example.test", "0000000000");
		store.markReserved(order.getId());
		payments.receive(payload(id(), order.getId(), "10000", "in", "123456"));
		var start = new CountDownLatch(1);
		var pool = Executors.newFixedThreadPool(2);
		try {
			var first = pool.submit(() -> {
				start.await();
				ticketEmail.deliverOne(order.getId());
				return null;
			});
			var second = pool.submit(() -> {
				start.await();
				ticketEmail.deliverOne(order.getId());
				return null;
			});
			start.countDown();
			first.get(10, TimeUnit.SECONDS);
			second.get(10, TimeUnit.SECONDS);
		}
		finally {
			pool.shutdownNow();
		}
		org.mockito.Mockito.verify(mailSender, org.mockito.Mockito.times(1))
			.send(any(org.springframework.mail.SimpleMailMessage.class));
		assertEquals("SENT", db.queryForObject("SELECT state FROM ticket_email_outbox WHERE booking_id=?", String.class,
				order.getId()));
	}

	@Test
	void sendsConfirmationThroughLocalSmtp() throws Exception {
		var order = store.createPending(buyer, UUID.randomUUID(), new BigDecimal("10000"),
				List.of(new ValidatedLine(UUID.randomUUID(), 1, new BigDecimal("10000"))), "Buyer",
				"buyer@example.test", "0000000000");
		store.markReserved(order.getId());
		payments.receive(payload(id(), order.getId(), "10000", "in", "123456"));
		var smtp = new com.icegreen.greenmail.util.GreenMail(
				new com.icegreen.greenmail.util.ServerSetup(0, "127.0.0.1", "smtp"));
		smtp.start();
		try {
			var sender = new org.springframework.mail.javamail.JavaMailSenderImpl();
			sender.setHost("127.0.0.1");
			sender.setPort(smtp.getSmtp().getPort());
			var service = new com.ticketbooking.booking_service.service.TicketEmailService(db, sender,
					transactionManager, true, "sender@example.test", "http://localhost:5173");
			service.deliverOne(order.getId());
			assertTrue(smtp.waitForIncomingEmail(3000, 1));
			var message = smtp.getReceivedMessages()[0];
			assertEquals("buyer@example.test",
					message.getRecipients(jakarta.mail.Message.RecipientType.TO)[0].toString());
			assertTrue(message.getContent().toString().contains("/bookings/" + order.getId() + "/success"));
			assertEquals("SENT", db.queryForObject("SELECT state FROM ticket_email_outbox WHERE booking_id=?",
					String.class, order.getId()));
		}
		finally {
			smtp.stop();
		}
	}

	@Test
	void ticketEmailQueueRollsBackWithTicketIssuance() {
		var order = store.createPending(buyer, UUID.randomUUID(), new BigDecimal("10000"),
				List.of(new ValidatedLine(UUID.randomUUID(), 1, new BigDecimal("10000"))), "Buyer",
				"buyer@example.test", "0000000000");
		store.markReserved(order.getId());
		var payment = payload(id(), order.getId(), "10000", "in", "123456");
		org.mockito.Mockito.doAnswer(invocation -> {
			invocation.callRealMethod();
			throw new IllegalStateException("failure after queue");
		}).doCallRealMethod().when(ticketService).issueForPaidBooking(any());
		assertThrows(IllegalStateException.class, () -> payments.receive(payment));
		assertEquals("RESERVED", state(order.getId()));
		assertEquals(0, db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class,
				order.getId()));
		assertEquals(0, db.queryForObject("SELECT count(*) FROM ticket_email_outbox WHERE booking_id=?", Integer.class,
				order.getId()));
		payments.processPending(payment.id());
		assertEquals("CONFIRMED", state(order.getId()));
		assertEquals(1, db.queryForObject("SELECT count(*) FROM ticket_email_outbox WHERE booking_id=?", Integer.class,
				order.getId()));
	}

	@Test
	void threePaidTicketsHaveStableUniqueQrAndOwnerOnlyDownloads() throws Exception {
		UUID event = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
		var order = store.createPending(buyer, event, new BigDecimal("10000"),
				List.of(new ValidatedLine(first, 2, new BigDecimal("2500")),
						new ValidatedLine(second, 1, new BigDecimal("5000"))));
		store.markReserved(order.getId());
		var owner = new com.ticketbooking.booking_service.client.dto.UserDto();
		owner.setId(buyer);
		owner.setRole("USER");
		var stranger = new com.ticketbooking.booking_service.client.dto.UserDto();
		stranger.setId(UUID.randomUUID());
		stranger.setRole("USER");
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		when(users.currentUser("Bearer owner")).thenReturn(owner);
		when(users.currentUser("Bearer stranger")).thenReturn(stranger);
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		String path = "/api/bookings/" + order.getId() + "/tickets";
		mvc.perform(get(path).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(0));
		var payment = payload(id(), order.getId(), "10000", "in", "123456");
		payments.receive(payment);
		payments.receive(payment);
		var ids = db.queryForList("SELECT id FROM issued_tickets WHERE booking_id=? ORDER BY id", UUID.class,
				order.getId());
		assertEquals(3, ids.size());
		assertEquals(3, new java.util.HashSet<>(ids).size());
		assertEquals(3, db.queryForObject("SELECT count(DISTINCT qr_secret) FROM issued_tickets WHERE booking_id=?",
				Integer.class, order.getId()));
		mvc.perform(get(path)).andExpect(status().isUnauthorized());
		mvc.perform(get(path).header("Authorization", "Bearer stranger")).andExpect(status().isNotFound());
		mvc.perform(get(path).header("Authorization", "Bearer admin"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(3));
		String list = mvc.perform(get(path).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.length()").value(3))
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertFalse(list.contains("qr_secret"));
		assertFalse(list.contains("EVENTPASS:T1:"));
		String qrPath = path + "/" + ids.get(0) + "/qr.png";
		mvc.perform(get(qrPath).header("Authorization", "Bearer stranger")).andExpect(status().isNotFound());
		mvc.perform(get(path + "/" + ids.get(0) + "/ticket.pdf").header("Authorization", "Bearer stranger"))
			.andExpect(status().isNotFound());
		mvc.perform(get(path + "/" + UUID.randomUUID() + "/qr.png").header("Authorization", "Bearer owner"))
			.andExpect(status().isNotFound());
		byte[] png = mvc.perform(get(qrPath).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andReturn()
			.getResponse()
			.getContentAsByteArray();
		byte[] again = mvc.perform(get(qrPath).header("Authorization", "Bearer owner"))
			.andReturn()
			.getResponse()
			.getContentAsByteArray();
		assertArrayEquals(png, again);
		var decoded = new java.util.HashSet<String>();
		for (UUID ticketId : ids) {
			byte[] bytes = mvc.perform(get(path + "/" + ticketId + "/qr.png").header("Authorization", "Bearer owner"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsByteArray();
			String payload = decodeQr(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes)));
			assertTrue(payload.startsWith("EVENTPASS:T1:"));
			decoded.add(payload);
		}
		assertEquals(3, decoded.size());
		byte[] pdf = mvc.perform(get(path + "/" + ids.get(0) + "/ticket.pdf").header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andReturn()
			.getResponse()
			.getContentAsByteArray();
		try (var document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
			assertEquals(1, document.getNumberOfPages());
			assertEquals(decodeQr(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png))),
					decodeQr(new org.apache.pdfbox.rendering.PDFRenderer(document).renderImageWithDPI(0, 150)));
		}
	}

	private String decodeQr(java.awt.image.BufferedImage image) throws Exception {
		int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
		var bitmap = new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(
				new com.google.zxing.RGBLuminanceSource(image.getWidth(), image.getHeight(), pixels)));
		return new com.google.zxing.MultiFormatReader().decode(bitmap).getText();
	}

	@Test
	void ticketFailureRollsBackConfirmationAndRecoveryIssuesOnce() {
		UUID order = booking();
		var payment = payload(id(), order, "10000", "in", "123456");
		doThrow(new IllegalStateException("simulated ticket failure")).doCallRealMethod()
			.when(ticketService)
			.issueForPaidBooking(any());
		assertThrows(IllegalStateException.class, () -> payments.receive(payment));
		assertEquals("RESERVED", state(order));
		assertEquals("PENDING", outcome(payment.id()));
		assertEquals(0,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, order));
		payments.recoverPending();
		payments.recoverPending();
		assertEquals("CONFIRMED", state(order));
		assertEquals("MATCHED", outcome(payment.id()));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, order));
	}

	@Test
	void recoveryRepairsOnlyProvenPaymentsAndPreservesExistingTickets() {
		UUID paid = booking();
		var payment = payload(id(), paid, "10000", "in", "123456");
		payments.receive(payment);
		var original = db.queryForObject("SELECT id FROM issued_tickets WHERE booking_id=?", UUID.class, paid);
		ticketService.recoverMissing();
		ticketService.recoverMissing();
		assertEquals(original, db.queryForObject("SELECT id FROM issued_tickets WHERE booking_id=?", UUID.class, paid));
		db.update("DELETE FROM issued_tickets WHERE booking_id=?", paid);
		ticketService.recoverMissing();
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, paid));

		UUID unproven = booking();
		db.update("UPDATE bookings SET status='CONFIRMED' WHERE id=?", unproven);
		ticketService.recoverMissing();
		assertEquals(0,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, unproven));
	}

	@Test
	void checkoutReturnsOnlyOwnersPaymentStateAndStableDeadline() throws Exception {
		UUID order = booking();
		var owner = new com.ticketbooking.booking_service.client.dto.UserDto();
		owner.setId(buyer);
		owner.setRole("USER");
		var stranger = new com.ticketbooking.booking_service.client.dto.UserDto();
		stranger.setId(UUID.randomUUID());
		stranger.setRole("USER");
		when(users.currentUser("Bearer owner")).thenReturn(owner);
		when(users.currentUser("Bearer stranger")).thenReturn(stranger);
		mvc.perform(get("/api/bookings/" + order).header("Authorization", "Bearer stranger"))
			.andExpect(status().isNotFound());
		mvc.perform(get("/api/bookings/" + order + "/payment-info").header("Authorization", "Bearer stranger"))
			.andExpect(status().isNotFound());
		var before = query.getById(order);
		mvc.perform(get("/api/bookings/" + order).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.paymentState").value("WAITING"))
			.andExpect(jsonPath("$.serverTime").exists());
		mvc.perform(get("/api/bookings/" + order + "/payment-info").header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.amount").value(10000))
			.andExpect(jsonPath("$.content").value(SepayPaymentService.reference(order)))
			.andExpect(jsonPath("$.account").value("123456"));
		assertEquals(before.getReservedUntil(), query.getById(order).getReservedUntil());
		var mismatch = payload(id(), order, "9999", "in", "123456");
		payments.receive(mismatch);
		mvc.perform(get("/api/bookings/" + order).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paymentState").value("REVIEW"));
		mvc.perform(get("/api/bookings/" + order + "/payment-info").header("Authorization", "Bearer owner"))
			.andExpect(status().isConflict());
		var correct = payload(id(), order, "10000", "in", "123456");
		payments.receive(correct);
		mvc.perform(get("/api/bookings/" + order).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CONFIRMED"))
			.andExpect(jsonPath("$.paymentState").value("REVIEW"));
		mvc.perform(get("/api/bookings/" + order + "/payment-info").header("Authorization", "Bearer owner"))
			.andExpect(status().isConflict());
	}

	@Test
	void checkoutShowsProcessingAndDisablesInstructionsByDefault() throws Exception {
		UUID order = booking();
		var owner = new com.ticketbooking.booking_service.client.dto.UserDto();
		owner.setId(buyer);
		owner.setRole("USER");
		when(users.currentUser("Bearer owner")).thenReturn(owner);
		var disabled = new SepayPaymentService(db, bookingRepository, inventory, "test-key", "123456", "VPBank", false,
				transactionManager, ticketService);
		var failure = assertThrows(org.springframework.web.server.ResponseStatusException.class,
				() -> disabled.instructions(query.getById(order)));
		assertEquals(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, failure.getStatusCode());
		var payment = payload(id(), order, "10000", "in", "123456");
		doThrow(new RuntimeException("offline")).when(inventory).status(order);
		assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> payments.receive(payment));
		mvc.perform(get("/api/bookings/" + order).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paymentState").value("PROCESSING"));
		mvc.perform(get("/api/bookings/" + order + "/payment-info").header("Authorization", "Bearer owner"))
			.andExpect(status().isConflict());
		doReturn(new EventInventoryClient.ReservationStatus("RESERVED", Instant.now())).when(inventory).status(order);
		payments.recoverPending();
		mvc.perform(get("/api/bookings/" + order).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paymentState").value("CONFIRMED"));
	}

	@Test
	void buyerCanFindOnlyTheirOwnBookingsAfterReturning() throws Exception {
		UUID own = booking();
		UUID otherBuyer = UUID.randomUUID();
		var other = store.createPending(otherBuyer, UUID.randomUUID(), BigDecimal.TEN,
				List.of(new ValidatedLine(UUID.randomUUID(), 1, BigDecimal.TEN)));
		var user = new com.ticketbooking.booking_service.client.dto.UserDto();
		user.setId(buyer);
		user.setRole("USER");
		when(users.currentUser("Bearer owner")).thenReturn(user);
		try {
			mvc.perform(get("/api/bookings/mine")).andExpect(status().isUnauthorized());
			mvc.perform(get("/api/bookings/mine").header("Authorization", "Bearer owner"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(own.toString()))
				.andExpect(jsonPath("$[0].paymentState").value("WAITING"));
		}
		finally {
			db.update("DELETE FROM booking_items WHERE booking_id=?", other.getId());
			db.update("DELETE FROM bookings WHERE id=?", other.getId());
		}
	}

	@Test
	void expiredOrderStillExposesReviewToOwnerWithoutReopeningPaymentInstructions() throws Exception {
		UUID order = booking();
		var owner = new com.ticketbooking.booking_service.client.dto.UserDto();
		owner.setId(buyer);
		owner.setRole("USER");
		when(users.currentUser("Bearer owner")).thenReturn(owner);
		var mismatch = payload(id(), order, "9999", "in", "123456");
		payments.receive(mismatch);
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(1)), order);
		mvc.perform(get("/api/bookings/" + order).header("Authorization", "Bearer owner"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"))
			.andExpect(jsonPath("$.paymentState").value("REVIEW"));
		mvc.perform(get("/api/bookings/" + order + "/payment-info").header("Authorization", "Bearer owner"))
			.andExpect(status().isConflict());
	}

	@Test
	void cancellationCauseDistinguishesCustomerFromExpiry() {
		UUID customerCancelled = booking();
		saga.cancelBooking(customerCancelled);
		assertEquals("CUSTOMER_CANCELLED", cancellationReason(customerCancelled));

		UUID expired = booking();
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(1)), expired);
		query.getById(expired);
		assertEquals("EXPIRED", cancellationReason(expired));
	}

	@Test
	void wrongAmountAccountDirectionAndLatePaymentGoToReview() {
		UUID order = booking();
		for (var request : List.of(payload(id(), order, "9999", "in", "123456"),
				payload(id(), order, "10000", "out", "123456"), payload(id(), order, "10000", "in", "different"))) {
			payments.receive(request);
			assertEquals("REVIEW", outcome(request.id()));
		}
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(1)), order);
		var late = payload(id(), order, "10000", "in", "123456");
		payments.receive(late);
		assertEquals("REVIEW", outcome(late.id()));
		assertEquals("RESERVED", state(order));
	}

	@RepeatedTest(10)
	void webhookAndCancelRaceNeverConfirmAReleasedOrder() throws Exception {
		UUID order = booking();
		var webhook = payload(id(), order, "10000", "in", "123456");
		var gate = new CountDownLatch(1);
		var executor = Executors.newFixedThreadPool(2);
		try {
			var paid = executor.submit(() -> {
				gate.await();
				payments.receive(webhook);
				return null;
			});
			var cancel = executor.submit(() -> {
				gate.await();
				try {
					saga.cancelBooking(order);
				}
				catch (RuntimeException ignored) {
				}
				return null;
			});
			gate.countDown();
			paid.get(20, TimeUnit.SECONDS);
			cancel.get(20, TimeUnit.SECONDS);
			String status = state(order);
			if (status.equals("CONFIRMED"))
				assertEquals("MATCHED", outcome(webhook.id()));
			else {
				assertEquals("CANCELLED", status);
				assertEquals("REVIEW", outcome(webhook.id()));
			}
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void releasedInventoryIsNotConfirmedAndUnavailableInventoryCanRetry() {
		UUID order = booking();
		var released = payload(id(), order, "10000", "in", "123456");
		when(inventory.status(order)).thenReturn(new EventInventoryClient.ReservationStatus("RELEASED", Instant.now()));
		payments.receive(released);
		assertEquals("REVIEW", outcome(released.id()));
		assertEquals("RESERVED", state(order));
		var retry = payload(id(), order, "10000", "in", "123456");
		doThrow(new RuntimeException("offline")).when(inventory).status(order);
		assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> payments.receive(retry));
		assertEquals("PENDING", outcome(retry.id()));
		doReturn(new EventInventoryClient.ReservationStatus("RESERVED", Instant.now())).when(inventory).status(order);
		payments.receive(retry);
		assertEquals("MATCHED", outcome(retry.id()));
	}

	@RepeatedTest(10)
	void webhookRacingExpiryCannotConfirmAfterStockIsReleased() throws Exception {
		UUID order = booking();
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(1)), order);
		var webhook = payload(id(), order, "10000", "in", "123456");
		var gate = new CountDownLatch(1);
		var executor = Executors.newFixedThreadPool(2);
		try {
			var paid = executor.submit(() -> {
				gate.await();
				payments.receive(webhook);
				return null;
			});
			var expiry = executor.submit(() -> {
				gate.await();
				query.getById(order);
				return null;
			});
			gate.countDown();
			paid.get(20, TimeUnit.SECONDS);
			expiry.get(20, TimeUnit.SECONDS);
			assertEquals("CANCELLED", state(order));
			assertEquals("REVIEW", outcome(webhook.id()));
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void timelyPaymentStillConfirmsIfDeadlinePassesWhileCheckingHeldInventory() {
		UUID order = booking();
		db.update("UPDATE bookings SET reserved_until=? WHERE id=?",
				java.sql.Timestamp.from(Instant.now().plusMillis(1100)), order);
		var webhook = payload(id(), order, "10000", "in", "123456");
		when(inventory.status(order)).thenAnswer(invocation -> {
			Thread.sleep(1500);
			return new EventInventoryClient.ReservationStatus("RESERVED", Instant.now());
		});
		payments.receive(webhook);
		assertEquals("MATCHED", outcome(webhook.id()));
		assertEquals("CONFIRMED", state(order));
	}

	@Test
	void timelyPaymentAfterExpiryUsesSeparateIdempotentHold() {
		UUID order = booking();
		db.update(
				"UPDATE bookings SET booking_time=?, reserved_until=?, status='CANCELLED', cancellation_reason='EXPIRED' WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(600)),
				java.sql.Timestamp.from(Instant.now().minusSeconds(60)), order);
		var current = payload(id(), order, "10000", "in", "123456");
		String paidAt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
			.withZone(ZoneId.of("Asia/Ho_Chi_Minh"))
			.format(Instant.now().minusSeconds(120));
		var timely = new SepayWebhookRequest(current.id(), current.gateway(), paidAt, current.accountNumber(),
				current.code(), current.content(), current.transferType(), current.transferAmount(),
				current.referenceCode());
		payments.receive(timely);
		payments.receive(timely);
		assertEquals("CONFIRMED", state(order));
		assertEquals("MATCHED", outcome(timely.id()));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, order));
		var captor = org.mockito.ArgumentCaptor
			.forClass(com.ticketbooking.booking_service.client.dto.InventoryRequest.class);
		org.mockito.Mockito.verify(inventory).reserve(captor.capture());
		assertNotEquals(order, captor.getValue().getBookingId());
	}

	@Test
	void onlyAdminCanRecordExternalResolutionAndItCannotBeRepeated() throws Exception {
		UUID order = booking();
		var payment = payload(id(), order, "9999", "in", "123456");
		payments.receive(payment);
		var customer = new com.ticketbooking.booking_service.client.dto.UserDto();
		customer.setId(UUID.randomUUID());
		customer.setRole("USER");
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		when(users.currentUser("Bearer customer")).thenReturn(customer);
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		String path = "/api/bookings/reconciliation/" + payment.id() + "/resolve-externally";
		String body = "{\"reason\":\"Handled outside the system\"}";
		mvc.perform(post("/api/bookings/reconciliation/" + payment.id() + "/approve")
			.header("Authorization", "Bearer customer")
			.contentType("application/json")
			.content(body)).andExpect(status().isForbidden());
		mvc.perform(post(path).header("Authorization", "Bearer customer").contentType("application/json").content(body))
			.andExpect(status().isForbidden());
		mvc.perform(post(path).header("Authorization", "Bearer admin").contentType("application/json").content(body))
			.andExpect(status().isOk());
		mvc.perform(post(path).header("Authorization", "Bearer admin").contentType("application/json").content(body))
			.andExpect(status().isConflict());
		assertEquals("RESOLVED_EXTERNALLY", outcome(payment.id()));
		assertEquals(admin.getId(), db.queryForObject("SELECT admin_id FROM reconciliation_actions WHERE provider_id=?",
				UUID.class, payment.id()));
		assertEquals("RESERVED", state(order));
	}

	@Test
	void latePaymentDoesNotReopenCustomerCancellationOrUnknownHistoricalCancellation() {
		for (String cancellation : List.of("CUSTOMER_CANCELLED", "UNKNOWN")) {
			UUID order = booking();
			db.update(
					"UPDATE bookings SET booking_time=?, reserved_until=?, status='CANCELLED', cancellation_reason=? WHERE id=?",
					java.sql.Timestamp.from(Instant.now().minusSeconds(600)),
					java.sql.Timestamp.from(Instant.now().minusSeconds(60)),
					cancellation.equals("UNKNOWN") ? null : cancellation, order);
			var payment = timelyPayload(order);
			payments.receive(payment);
			assertEquals("REVIEW", outcome(payment.id()));
			assertEquals("CANCELLED", state(order));
		}
		org.mockito.Mockito.verify(inventory, org.mockito.Mockito.never()).reserve(any());
	}

	@Test
	void unavailableInventoryGoesToReviewAndTransportFailureCanBeRetried() {
		UUID order = booking();
		db.update(
				"UPDATE bookings SET booking_time=?, reserved_until=?, status='CANCELLED', cancellation_reason='EXPIRED' WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(600)),
				java.sql.Timestamp.from(Instant.now().minusSeconds(60)), order);
		var payment = timelyPayload(order);
		doThrow(new RuntimeException("timeout")).doNothing().when(inventory).reserve(any());
		assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> payments.receive(payment));
		assertEquals("PENDING", outcome(payment.id()));
		payments.recoverPending();
		assertEquals("MATCHED", outcome(payment.id()));
		var requests = org.mockito.ArgumentCaptor
			.forClass(com.ticketbooking.booking_service.client.dto.InventoryRequest.class);
		org.mockito.Mockito.verify(inventory, org.mockito.Mockito.times(2)).reserve(requests.capture());
		assertEquals(requests.getAllValues().get(0).getBookingId(), requests.getAllValues().get(1).getBookingId());

		UUID another = booking();
		db.update(
				"UPDATE bookings SET booking_time=?, reserved_until=?, status='CANCELLED', cancellation_reason='EXPIRED' WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(600)),
				java.sql.Timestamp.from(Instant.now().minusSeconds(60)), another);
		var insufficient = timelyPayload(another);
		doThrow(new com.ticketbooking.booking_service.exception.InvalidBookingRequestException("insufficient"))
			.when(inventory)
			.reserve(any());
		payments.receive(insufficient);
		assertEquals("REVIEW", outcome(insufficient.id()));
		assertEquals("CANCELLED", state(another));
	}

	@Test
	void adminApprovalRequiresMoneyAndHeldStockAndRecordsResult() throws Exception {
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		UUID order = booking();
		var underpaid = payload(id(), order, "9999", "in", "123456");
		payments.receive(underpaid);
		String body = "{\"reason\":\"Verified transfer\"}";
		mvc.perform(post("/api/bookings/reconciliation/" + underpaid.id() + "/approve")
			.header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content(body)).andExpect(status().isOk());
		assertEquals("REVIEW", outcome(underpaid.id()));
		assertEquals("RESERVED", state(order));
		assertEquals("APPROVAL_REJECTED",
				db.queryForObject(
						"SELECT action FROM reconciliation_actions WHERE provider_id=? ORDER BY id DESC LIMIT 1",
						String.class, underpaid.id()));
		var overpaid = payload(id(), order, "10001", "in", "123456");
		payments.receive(overpaid);
		mvc.perform(post("/api/bookings/reconciliation/" + overpaid.id() + "/approve")
			.header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content(body)).andExpect(status().isOk());
		assertEquals("MATCHED", outcome(overpaid.id()));
		assertEquals("CONFIRMED", state(order));
		assertEquals("APPROVED",
				db.queryForObject(
						"SELECT action FROM reconciliation_actions WHERE provider_id=? ORDER BY id DESC LIMIT 1",
						String.class, overpaid.id()));
		assertEquals(1,
				db.queryForObject("SELECT count(*) FROM issued_tickets WHERE booking_id=?", Integer.class, order));
	}

	@Test
	void adminCanLinkAnUnmatchedIncomingPaymentAndRecoverApprovalAfterTimeout() throws Exception {
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		UUID order = booking();
		var original = payload(id(), order, "10000", "in", "123456");
		var missingReference = new SepayWebhookRequest(original.id(), original.gateway(), original.transactionDate(),
				original.accountNumber(), null, "no booking code", original.transferType(), original.transferAmount(),
				original.referenceCode());
		payments.receive(missingReference);
		assertEquals("REVIEW", outcome(original.id()));
		doThrow(new RuntimeException("offline"))
			.doReturn(new EventInventoryClient.ReservationStatus("RESERVED", Instant.now()))
			.when(inventory)
			.status(order);
		String body = "{\"reason\":\"Verified bank statement\",\"bookingId\":\"" + order + "\"}";
		mvc.perform(post("/api/bookings/reconciliation/" + original.id() + "/approve")
			.header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content(body)).andExpect(status().isServiceUnavailable());
		assertEquals("PENDING_ADMIN", outcome(original.id()));
		payments.recoverPending();
		assertEquals("MATCHED", outcome(original.id()));
		assertEquals("CONFIRMED", state(order));
		assertEquals(1, db.queryForObject(
				"SELECT count(*) FROM reconciliation_actions WHERE provider_id=? AND action='APPROVED' AND admin_id=?",
				Integer.class, original.id(), admin.getId()));
	}

	@Test
	void adminCannotApproveWrongBankOrAnUnheldReservation() throws Exception {
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		UUID order = booking();
		var wrongAccount = payload(id(), order, "10000", "in", "different");
		payments.receive(wrongAccount);
		String body = "{\"reason\":\"Review\"}";
		mvc.perform(post("/api/bookings/reconciliation/" + wrongAccount.id() + "/approve")
			.header("Authorization", "Bearer admin")
			.contentType("application/json")
			.content(body)).andExpect(status().isOk());
		assertEquals("REVIEW", outcome(wrongAccount.id()));
		var extra = payload(id(), order, "10001", "in", "123456");
		payments.receive(extra);
		when(inventory.status(order)).thenReturn(new EventInventoryClient.ReservationStatus("RELEASED", Instant.now()));
		mvc.perform(
				post("/api/bookings/reconciliation/" + extra.id() + "/approve").header("Authorization", "Bearer admin")
					.contentType("application/json")
					.content(body))
			.andExpect(status().isOk());
		assertEquals("REVIEW", outcome(extra.id()));
		assertEquals("RESERVED", state(order));
	}

	@Test
	void adminCannotReacquireStockForPaymentMadeAfterExpiry() throws Exception {
		var admin = new com.ticketbooking.booking_service.client.dto.UserDto();
		admin.setId(UUID.randomUUID());
		admin.setRole("ADMIN");
		when(users.currentUser("Bearer admin")).thenReturn(admin);
		UUID order = booking();
		db.update(
				"UPDATE bookings SET booking_time=?, reserved_until=?, status='CANCELLED', cancellation_reason='EXPIRED' WHERE id=?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(600)),
				java.sql.Timestamp.from(Instant.now().minusSeconds(60)), order);
		var late = payload(id(), order, "10000", "in", "123456");
		payments.receive(late);
		mvc.perform(
				post("/api/bookings/reconciliation/" + late.id() + "/approve").header("Authorization", "Bearer admin")
					.contentType("application/json")
					.content("{\"reason\":\"Review late transfer\"}"))
			.andExpect(status().isOk());
		assertEquals("REVIEW", outcome(late.id()));
		assertEquals("CANCELLED", state(order));
		org.mockito.Mockito.verify(inventory, org.mockito.Mockito.never()).reserve(any());
	}

	@RepeatedTest(5)
	void simultaneousAdminApprovalsHaveOneWinnerAndOneAuditResult() throws Exception {
		UUID order = booking();
		var overpaid = payload(id(), order, "10001", "in", "123456");
		payments.receive(overpaid);
		UUID admin = UUID.randomUUID();
		var start = new CountDownLatch(1);
		var pool = Executors.newFixedThreadPool(2);
		try {
			var attempts = java.util.stream.IntStream.range(0, 2).mapToObj(i -> pool.submit(() -> {
				start.await();
				try {
					payments.requestAdminApproval(overpaid.id(), admin, "Verified", null);
					return true;
				}
				catch (org.springframework.web.server.ResponseStatusException ex) {
					assertEquals(org.springframework.http.HttpStatus.CONFLICT, ex.getStatusCode());
					return false;
				}
			})).toList();
			start.countDown();
			int successes = 0;
			for (var attempt : attempts)
				if (attempt.get(20, TimeUnit.SECONDS))
					successes++;
			assertEquals(1, successes);
			assertEquals("MATCHED", outcome(overpaid.id()));
			assertEquals(1,
					db.queryForObject(
							"SELECT count(*) FROM reconciliation_actions WHERE provider_id=? AND action='APPROVED'",
							Integer.class, overpaid.id()));
		}
		finally {
			pool.shutdownNow();
		}
	}

	private SepayWebhookRequest timelyPayload(UUID order) {
		var p = payload(id(), order, "10000", "in", "123456");
		String time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
			.withZone(ZoneId.of("Asia/Ho_Chi_Minh"))
			.format(Instant.now().minusSeconds(120));
		return new SepayWebhookRequest(p.id(), p.gateway(), time, p.accountNumber(), p.code(), p.content(),
				p.transferType(), p.transferAmount(), p.referenceCode());
	}

	private UUID booking() {
		var order = store.createPending(buyer, UUID.randomUUID(), new BigDecimal("10000"),
				List.of(new ValidatedLine(UUID.randomUUID(), 1, new BigDecimal("10000"))));
		store.markReserved(order.getId());
		return order.getId();
	}

	private long id() {
		long id = nextId++;
		transactionIds.add(id);
		return id;
	}

	private String state(UUID id) {
		return db.queryForObject("SELECT status FROM bookings WHERE id=?", String.class, id);
	}

	private String cancellationReason(UUID id) {
		return db.queryForObject("SELECT cancellation_reason FROM bookings WHERE id=?", String.class, id);
	}

	private String outcome(long id) {
		return db.queryForObject("SELECT outcome FROM sepay_transactions WHERE provider_id=?", String.class, id);
	}

	private SepayWebhookRequest payload(long id, UUID order, String amount, String direction, String account) {
		return new SepayWebhookRequest(id, "VPBank",
				DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
					.withZone(ZoneId.of("Asia/Ho_Chi_Minh"))
					.format(Instant.now()),
				account, null, SepayPaymentService.reference(order), direction, new BigDecimal(amount),
				"test-reference");
	}

	private String json(long id, UUID order, int amount, String direction, String account) {
		var p = payload(id, order, Integer.toString(amount), direction, account);
		return "{\"id\":" + id + ",\"gateway\":\"VPBank\",\"transactionDate\":\"" + p.transactionDate()
				+ "\",\"accountNumber\":\"" + account + "\",\"transferType\":\"" + direction + "\",\"transferAmount\":"
				+ amount + ",\"content\":\"" + p.content() + "\"}";
	}

}
