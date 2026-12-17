package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.UserDto;
import com.ticketbooking.booking_service.controller.BookingController;
import com.ticketbooking.booking_service.dto.CreateBookingRequest;
import com.ticketbooking.booking_service.repository.BookingRepository;
import com.ticketbooking.booking_service.saga.BookingSagaOrchestrator;
import com.ticketbooking.booking_service.service.BookingQueryService;
import com.ticketbooking.booking_service.service.SepayPaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingSessionTests {

	private final UserServiceClient users = mock(UserServiceClient.class);
	private final BookingRepository bookings = mock(BookingRepository.class);
	private final BookingSagaOrchestrator saga = mock(BookingSagaOrchestrator.class);
	private final BookingQueryService query = mock(BookingQueryService.class);
	private final BookingController controller = new BookingController(users, bookings, saga, query, mock(SepayPaymentService.class));

	@Test
	void rejectsMissingSessionAndDifferentBuyerBeforeReserving() {
		var request = new CreateBookingRequest();
		request.setUserId(UUID.randomUUID());
		var anonymous = assertThrows(ResponseStatusException.class, () -> controller.createBooking(null, request));
		assertEquals(HttpStatus.UNAUTHORIZED, anonymous.getStatusCode());
		verifyNoInteractions(users);
		var user = new UserDto();
		user.setId(UUID.randomUUID());
		when(users.currentUser("Bearer session")).thenReturn(user);
		var mismatch = assertThrows(ResponseStatusException.class,
				() -> controller.createBooking("Bearer session", request));
		assertEquals(HttpStatus.FORBIDDEN, mismatch.getStatusCode());
		verifyNoInteractions(saga);
		request.setUserId(user.getId());
		assertEquals(HttpStatus.FORBIDDEN, controller.createBooking("Bearer session", request).getStatusCode());
		verifyNoInteractions(saga);
		user.setEmailVerified(true);
		controller.createBooking("Bearer session", request);
		verify(saga).startBooking(request);
	}

	@Test
	void checksOwnershipBeforeReadingOrChangingOrder() {
		var user = new UserDto();
		user.setId(UUID.randomUUID());
		var order = UUID.randomUUID();
		when(users.currentUser("Bearer session")).thenReturn(user);
		assertThrows(ResponseStatusException.class, () -> controller.getBooking("Bearer session", order));
		assertThrows(ResponseStatusException.class, () -> controller.cancelBooking("Bearer session", order));
		assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class, controller::confirmPayment).getStatusCode());
		verifyNoInteractions(saga, query);
		when(bookings.existsByIdAndUserId(order, user.getId())).thenReturn(true);
		controller.getBooking("Bearer session", order);
		verify(query).getById(order);
	}

}
