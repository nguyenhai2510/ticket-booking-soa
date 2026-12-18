package com.ticketbooking.booking_service.service;

import com.ticketbooking.booking_service.client.dto.EventDetailDto;
import com.ticketbooking.booking_service.client.dto.TicketCategoryDto;
import com.ticketbooking.booking_service.dto.CreateBookingItemRequest;
import com.ticketbooking.booking_service.dto.CreateBookingRequest;
import com.ticketbooking.booking_service.exception.InvalidBookingRequestException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class BookingValidationService {

	public record ValidatedLine(UUID ticketCategoryId, int quantity, BigDecimal unitPrice) {
	}

	public record ValidatedBooking(List<ValidatedLine> lines, BigDecimal totalAmount) {
	}

	public ValidatedBooking validateAgainstEvent(CreateBookingRequest request, EventDetailDto event) {
		if (!event.getId().equals(request.getEventId())) {
			throw new InvalidBookingRequestException("Event id mismatch");
		}
		Instant now = Instant.now();
		if (event.getPublicationStatus() != null && !"PUBLISHED".equals(event.getPublicationStatus()))
			throw new InvalidBookingRequestException("Event is not available for booking");
		if (event.getEventDate() != null && !now.isBefore(event.getEventDate().atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toInstant()))
			throw new InvalidBookingRequestException("Event has already started");
		if (event.getSalesStartAt() == null || event.getSalesEndAt() == null
				|| now.isBefore(event.getSalesStartAt()) || !now.isBefore(event.getSalesEndAt())) {
			throw new InvalidBookingRequestException("Event is not currently on sale");
		}

		Map<UUID, TicketCategoryDto> categoriesById = new HashMap<>();
		if (event.getTicketCategories() != null) {
			for (TicketCategoryDto category : event.getTicketCategories()) {
				categoriesById.put(category.getId(), category);
			}
		}

		// Combine duplicate category lines before checking stock and the order limit.
		Map<UUID, Integer> quantities = new LinkedHashMap<>();
		long totalQuantity = 0;
		int limit = event.getMaxTicketsPerOrder() == null ? 10 : event.getMaxTicketsPerOrder();
		if (limit < 1) {
			throw new InvalidBookingRequestException("Event ticket limit is invalid");
		}
		for (CreateBookingItemRequest item : request.getItems()) {
			if (item == null || item.getTicketCategoryId() == null || item.getQuantity() == null
					|| item.getQuantity() < 1) {
				throw new InvalidBookingRequestException("Each ticket quantity must be positive");
			}
			totalQuantity += item.getQuantity();
			if (totalQuantity > limit) {
				throw new InvalidBookingRequestException("A booking may contain at most " + limit + " tickets");
			}
			quantities.merge(item.getTicketCategoryId(), item.getQuantity(), Integer::sum);
		}

		BigDecimal total = BigDecimal.ZERO;
		List<ValidatedLine> lines = quantities.entrySet().stream().map(item -> {
			TicketCategoryDto category = categoriesById.get(item.getKey());
			if (category == null) {
				throw new InvalidBookingRequestException(
						"Ticket category " + item.getKey() + " does not belong to this event");
			}
			if (category.getAvailableQuantity() == null || category.getAvailableQuantity() < item.getValue()) {
				throw new InvalidBookingRequestException("Not enough tickets for category: " + category.getName());
			}
			if (category.getPrice() == null || category.getPrice().signum() < 0) {
				throw new InvalidBookingRequestException("Category price is missing: " + category.getName());
			}
			return new ValidatedLine(item.getKey(), item.getValue(), category.getPrice());
		}).toList();

		for (ValidatedLine line : lines) {
			total = total.add(line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())));
		}

		return new ValidatedBooking(lines, total);
	}

}
