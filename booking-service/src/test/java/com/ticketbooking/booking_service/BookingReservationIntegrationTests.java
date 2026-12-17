package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.client.EventServiceClient;
import com.ticketbooking.booking_service.client.dto.EventDetailDto;
import com.ticketbooking.booking_service.client.dto.TicketCategoryDto;
import com.ticketbooking.booking_service.dto.CreateBookingItemRequest;
import com.ticketbooking.booking_service.dto.CreateBookingRequest;
import com.ticketbooking.booking_service.entity.BookingStatus;
import com.ticketbooking.booking_service.saga.BookingSagaOrchestrator;
import com.ticketbooking.booking_service.service.BookingQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
class BookingReservationIntegrationTests {

	@Autowired BookingSagaOrchestrator saga;
	@Autowired BookingQueryService query;
	@Autowired JdbcTemplate db;
	@MockitoBean EventServiceClient events;
	@MockitoBean EventInventoryClient inventory;

	@Test
	void concurrentOrdersForSameBuyerCannotBothReserve() throws Exception {
		UUID userId = UUID.randomUUID();
		UUID eventId = UUID.randomUUID();
		UUID categoryId = UUID.randomUUID();
		var category = new TicketCategoryDto();
		category.setId(categoryId);
		category.setAvailableQuantity(50);
		category.setPrice(new BigDecimal("120000"));
		var event = new EventDetailDto();
		event.setId(eventId);
		event.setSalesStartAt(Instant.now().minusSeconds(60));
		event.setSalesEndAt(Instant.now().plusSeconds(3600));
		event.setTicketCategories(List.of(category));
		when(events.getEvent(eventId)).thenReturn(event);
		var item = new CreateBookingItemRequest();
		item.setTicketCategoryId(categoryId);
		item.setQuantity(2);
		var request = new CreateBookingRequest();
		request.setUserId(userId);
		request.setEventId(eventId);
		request.setItems(List.of(item));
		var start = new CountDownLatch(1);
		var executor = Executors.newFixedThreadPool(2);
		try {
			var first = executor.submit(() -> { start.await(); return saga.startBooking(request); });
			var second = executor.submit(() -> { start.await(); return saga.startBooking(request); });
			Instant before = Instant.now();
			start.countDown();
			int successes = 0;
			int conflicts = 0;
			for (var future : List.of(first, second)) {
				try {
					var booking = future.get(20, TimeUnit.SECONDS);
					successes++;
					assertEquals(BookingStatus.RESERVED, booking.getStatus());
					assertEquals(0, new BigDecimal("240000").compareTo(booking.getTotalAmount()));
					assertTrue(Duration.between(before, booking.getReservedUntil()).toSeconds() >= 299);
					assertEquals(booking.getReservedUntil(), query.getById(booking.getId()).getReservedUntil());
				}
				catch (java.util.concurrent.ExecutionException ex) {
					assertInstanceOf(com.ticketbooking.booking_service.exception.InventoryConflictException.class, ex.getCause());
					conflicts++;
				}
			}
			assertEquals(1, successes);
			assertEquals(1, conflicts);
			verify(inventory, times(1)).reserve(any());
		}
		finally {
			executor.shutdownNow();
			db.update("DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE user_id = ?)", userId);
			db.update("DELETE FROM bookings WHERE user_id = ?", userId);
		}
	}

	@Test
	void unknownInventoryOutcomeRemainsPendingInsteadOfReleasingTheSlot() {
		UUID userId = UUID.randomUUID();
		UUID eventId = UUID.randomUUID();
		UUID categoryId = UUID.randomUUID();
		var category = new TicketCategoryDto();
		category.setId(categoryId);
		category.setAvailableQuantity(10);
		category.setPrice(BigDecimal.TEN);
		var event = new EventDetailDto();
		event.setId(eventId);
		event.setSalesStartAt(Instant.now().minusSeconds(60));
		event.setSalesEndAt(Instant.now().plusSeconds(60));
		event.setTicketCategories(List.of(category));
		when(events.getEvent(eventId)).thenReturn(event);
		doThrow(new RuntimeException("simulated timeout")).when(inventory).reserve(any());
		var item = new CreateBookingItemRequest();
		item.setTicketCategoryId(categoryId);
		item.setQuantity(1);
		var request = new CreateBookingRequest();
		request.setUserId(userId);
		request.setEventId(eventId);
		request.setItems(List.of(item));
		try {
			assertThrows(com.ticketbooking.booking_service.exception.SagaStepNotReadyException.class,
					() -> saga.startBooking(request));
			assertEquals("PENDING", db.queryForObject("SELECT status FROM bookings WHERE user_id = ?", String.class, userId));
			assertThrows(com.ticketbooking.booking_service.exception.InventoryConflictException.class,
					() -> saga.startBooking(request));
			verify(inventory, never()).release(any());
		}
		finally {
			db.update("DELETE FROM booking_items WHERE booking_id IN (SELECT id FROM bookings WHERE user_id = ?)", userId);
			db.update("DELETE FROM bookings WHERE user_id = ?", userId);
		}
	}
}
