package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.dto.EventDetailDto;
import com.ticketbooking.booking_service.client.dto.TicketCategoryDto;
import com.ticketbooking.booking_service.dto.CreateBookingItemRequest;
import com.ticketbooking.booking_service.dto.CreateBookingRequest;
import com.ticketbooking.booking_service.exception.InvalidBookingRequestException;
import com.ticketbooking.booking_service.service.BookingValidationService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BookingValidationTests {

	private final BookingValidationService service = new BookingValidationService();

	@Test
	void combinesRepeatedCategoriesAndUsesServerPrices() {
		UUID eventId = UUID.randomUUID();
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		var result = service.validateAgainstEvent(request(eventId, item(first, 2), item(first, 1), item(second, 2)),
				event(eventId, category(first, "150000", 3), category(second, "200000", 4)));
		assertEquals(2, result.lines().size());
		assertEquals(3, result.lines().get(0).quantity());
		assertEquals(0, new BigDecimal("850000").compareTo(result.totalAmount()));
	}

	@Test
	void rejectsCombinedQuantityBeyondStockOrOrderLimitAndForeignCategory() {
		UUID eventId = UUID.randomUUID();
		UUID categoryId = UUID.randomUUID();
		var event = event(eventId, category(categoryId, "100", 5));
		assertThrows(InvalidBookingRequestException.class, () -> service.validateAgainstEvent(
				request(eventId, item(categoryId, 3), item(categoryId, 3)), event));
		assertThrows(InvalidBookingRequestException.class, () -> service.validateAgainstEvent(
				request(eventId, item(categoryId, 10), item(categoryId, 1)), event));
		assertThrows(InvalidBookingRequestException.class, () -> service.validateAgainstEvent(
				request(eventId, item(UUID.randomUUID(), 1)), event));
		assertThrows(InvalidBookingRequestException.class, () -> service.validateAgainstEvent(
				request(eventId, item(categoryId, 0)), event));
	}

	@Test
	void honorsTheEventSpecificLimit() {
		UUID eventId = UUID.randomUUID();
		UUID categoryId = UUID.randomUUID();
		var event = event(eventId, category(categoryId, "100", 20));
		event.setMaxTicketsPerOrder(12);
		assertEquals(12, service.validateAgainstEvent(request(eventId, item(categoryId, 12)), event)
				.lines().get(0).quantity());
		event.setMaxTicketsPerOrder(2);
		assertThrows(InvalidBookingRequestException.class,
				() -> service.validateAgainstEvent(request(eventId, item(categoryId, 3)), event));
	}

	@Test
	void rejectsMissingFutureAndClosedSalesWindows() {
		UUID eventId = UUID.randomUUID();
		UUID categoryId = UUID.randomUUID();
		var event = event(eventId, category(categoryId, "100", 20));
		var request = request(eventId, item(categoryId, 1));
		event.setSalesStartAt(null);
		assertThrows(InvalidBookingRequestException.class, () -> service.validateAgainstEvent(request, event));
		event.setSalesStartAt(Instant.now().plusSeconds(20));
		event.setSalesEndAt(Instant.now().plusSeconds(100));
		assertThrows(InvalidBookingRequestException.class, () -> service.validateAgainstEvent(request, event));
		event.setSalesStartAt(Instant.now().minusSeconds(100));
		event.setSalesEndAt(Instant.now().minusSeconds(20));
		assertThrows(InvalidBookingRequestException.class, () -> service.validateAgainstEvent(request, event));
	}

	private static CreateBookingRequest request(UUID eventId, CreateBookingItemRequest... items) {
		var request = new CreateBookingRequest();
		request.setEventId(eventId);
		request.setItems(List.of(items));
		return request;
	}

	private static CreateBookingItemRequest item(UUID id, int quantity) {
		var item = new CreateBookingItemRequest();
		item.setTicketCategoryId(id);
		item.setQuantity(quantity);
		return item;
	}

	private static EventDetailDto event(UUID id, TicketCategoryDto... categories) {
		var event = new EventDetailDto();
		event.setId(id);
		event.setSalesStartAt(Instant.now().minusSeconds(60));
		event.setSalesEndAt(Instant.now().plusSeconds(60));
		event.setTicketCategories(List.of(categories));
		return event;
	}

	private static TicketCategoryDto category(UUID id, String price, int available) {
		var category = new TicketCategoryDto();
		category.setId(id);
		category.setPrice(new BigDecimal(price));
		category.setAvailableQuantity(available);
		return category;
	}
}
