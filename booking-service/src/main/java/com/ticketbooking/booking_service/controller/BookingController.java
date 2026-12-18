package com.ticketbooking.booking_service.controller;

import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.UserDto;
import com.ticketbooking.booking_service.repository.BookingRepository;
import org.springframework.web.server.ResponseStatusException;
import com.ticketbooking.booking_service.dto.BookingResponse;
import com.ticketbooking.booking_service.dto.CreateBookingRequest;
import com.ticketbooking.booking_service.saga.BookingSagaOrchestrator;
import com.ticketbooking.booking_service.service.BookingQueryService;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

	private final BookingSagaOrchestrator sagaOrchestrator;

	private final BookingQueryService bookingQueryService;

	private final UserServiceClient users;

	private final BookingRepository bookings;
	private final SepayPaymentService payments;

	public BookingController(UserServiceClient users, BookingRepository bookings,
			BookingSagaOrchestrator sagaOrchestrator, BookingQueryService bookingQueryService, SepayPaymentService payments) {
		this.users = users;
		this.bookings = bookings;
		this.sagaOrchestrator = sagaOrchestrator;
		this.bookingQueryService = bookingQueryService;
		this.payments = payments;
	}

	@PostMapping
	public ResponseEntity<BookingResponse> createBooking(@RequestHeader(value = "Authorization", required = false) String authorization,
			@Valid @RequestBody CreateBookingRequest request) {
		UserDto user = authenticate(authorization);
		if (!user.getId().equals(request.getUserId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		if (!user.isEmailVerified()) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).header("X-Reason", "EMAIL_UNVERIFIED").build();
		}
		if (request.getContactEmail() != null && !request.getContactEmail().equalsIgnoreCase(user.getEmail())) {
			throw new com.ticketbooking.booking_service.exception.InventoryConflictException("Email đã xác minh đã thay đổi. Vui lòng kiểm tra lại thông tin.");
		}
		request.setUserId(user.getId());
		request.setContactEmail(user.getEmail());
		BookingResponse response = sagaOrchestrator.startBooking(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping("/{id}")
	public ResponseEntity<BookingResponse> getBooking(@RequestHeader(value = "Authorization", required = false) String authorization,
			@PathVariable UUID id) {
		requireAccess(authorization, id);
		return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(bookingQueryService.getById(id));
	}

	@GetMapping("/mine")
	public ResponseEntity<java.util.List<BookingResponse>> myBookings(@RequestHeader(value = "Authorization", required = false) String authorization) {
		return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(bookingQueryService.getForUser(authenticate(authorization).getId()));
	}

	@GetMapping("/{id}/payment-info")
	public ResponseEntity<SepayPaymentService.PaymentInstructions> paymentInfo(@RequestHeader(value = "Authorization", required = false) String authorization,
			@PathVariable UUID id) {
		requireAccess(authorization, id);
		return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(payments.instructions(bookingQueryService.getById(id)));
	}

	@PostMapping("/{id}/confirm-payment")
	public void confirmPayment() {
		throw new ResponseStatusException(HttpStatus.FORBIDDEN);
	}

	@PostMapping("/{id}/cancel")
	public ResponseEntity<BookingResponse> cancelBooking(@RequestHeader(value = "Authorization", required = false) String authorization,
			@PathVariable UUID id) {
		requireAccess(authorization, id);
		return ResponseEntity.ok(sagaOrchestrator.cancelBooking(id));
	}

	private UserDto authenticate(String authorization) {
		if (authorization == null || authorization.isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		return users.currentUser(authorization);
	}

	private void requireAccess(String authorization, UUID id) {
		UserDto user = authenticate(authorization);
		if (!"ADMIN".equals(user.getRole()) && !bookings.existsByIdAndUserId(id, user.getId())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
	}
}
