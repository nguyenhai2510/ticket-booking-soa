package com.ticketbooking.booking_service.controller;

import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.repository.BookingRepository;
import com.ticketbooking.booking_service.service.TicketService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings/{bookingId}/tickets")
public class TicketController {
	private final UserServiceClient users;
	private final BookingRepository bookings;
	private final TicketService tickets;

	public TicketController(UserServiceClient users, BookingRepository bookings, TicketService tickets) {
		this.users = users; this.bookings = bookings; this.tickets = tickets;
	}

	private void requireAccess(String authorization, UUID bookingId) {
		if (authorization == null || authorization.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		var user = users.currentUser(authorization);
		if (user == null || user.getId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		if (!"ADMIN".equals(user.getRole()) && !bookings.existsByIdAndUserId(bookingId, user.getId()))
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		if (!bookings.existsById(bookingId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
	}

	@GetMapping
	public ResponseEntity<List<TicketService.TicketView>> list(@RequestHeader(value="Authorization", required=false) String authorization,
			@PathVariable UUID bookingId) {
		requireAccess(authorization, bookingId);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tickets.list(bookingId));
	}

	@GetMapping("/{ticketId}/qr.png")
	public ResponseEntity<byte[]> png(@RequestHeader(value="Authorization", required=false) String authorization,
			@PathVariable UUID bookingId, @PathVariable UUID ticketId) {
		requireAccess(authorization, bookingId);
		return download(tickets.png(bookingId, ticketId), MediaType.IMAGE_PNG, ticketId + ".png");
	}

	@GetMapping("/{ticketId}/ticket.pdf")
	public ResponseEntity<byte[]> pdf(@RequestHeader(value="Authorization", required=false) String authorization,
			@PathVariable UUID bookingId, @PathVariable UUID ticketId) {
		requireAccess(authorization, bookingId);
		return download(tickets.pdf(bookingId, ticketId), MediaType.APPLICATION_PDF, ticketId + ".pdf");
	}

	private ResponseEntity<byte[]> download(byte[] bytes, MediaType type, String filename) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(type)
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString()).body(bytes);
	}
}
