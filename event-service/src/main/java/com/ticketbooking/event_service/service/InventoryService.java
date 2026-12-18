package com.ticketbooking.event_service.service;

import com.ticketbooking.event_service.dto.InventoryItemRequest;
import com.ticketbooking.event_service.dto.InventoryRequest;
import com.ticketbooking.event_service.entity.TicketCategory;
import com.ticketbooking.event_service.exception.InsufficientInventoryException;
import com.ticketbooking.event_service.exception.TicketCategoryNotFoundException;
import com.ticketbooking.event_service.repository.TicketCategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;
import java.util.Map;
import java.util.TreeMap;

@Service
public class InventoryService {

	public record ReservationStatus(String state, java.time.Instant reservedAt) {
	}

	private final TicketCategoryRepository ticketCategoryRepository;

	private final JdbcTemplate jdbc;

	public InventoryService(TicketCategoryRepository ticketCategoryRepository, JdbcTemplate jdbc) {
		this.ticketCategoryRepository = ticketCategoryRepository;
		this.jdbc = jdbc;
	}

	@Transactional
	public void reserve(InventoryRequest request) {
		validateRequest(request);
		Map<UUID, Integer> quantities = quantities(request);
		String signature = quantities.toString();
		int inserted = jdbc.update("""
				INSERT INTO inventory_reservations (booking_id, items_signature, state, reserved_at)
				VALUES (?, ?, 'RESERVED', CURRENT_TIMESTAMP) ON CONFLICT (booking_id) DO NOTHING
				""", request.getBookingId(), signature);
		if (inserted == 0) {
			var entry = ledger(request.getBookingId());
			validateLedger(entry, signature);
			if ("RESERVED".equals(entry.get("state")))
				return;
			throw new IllegalArgumentException("Reservation already released");
		}
		for (var item : quantities.entrySet()) {
			TicketCategory category = loadCategory(item.getKey());
			if (!"PUBLISHED".equals(category.getEvent().getPublicationStatus()))
				throw new IllegalArgumentException("Cannot reserve tickets for a draft event");
			if (!request.isRecovery()) {
				var event = category.getEvent();
				var now = java.time.Instant.now();
				if (event.getSalesStartAt() == null || event.getSalesEndAt() == null || event.getEventDate() == null
						|| now.isBefore(event.getSalesStartAt()) || !now.isBefore(event.getSalesEndAt()) || !now
							.isBefore(event.getEventDate().atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toInstant()))
					throw new IllegalArgumentException("Event is not currently on sale");
			}
			int available = category.getAvailableQuantity();
			int quantity = item.getValue();
			if (available < quantity) {
				throw new InsufficientInventoryException("Not enough tickets for category: " + category.getName());
			}
			category.setAvailableQuantity(available - quantity);
			ticketCategoryRepository.save(category);
		}
	}

	@Transactional
	public void release(InventoryRequest request) {
		validateRequest(request);
		Map<UUID, Integer> quantities = quantities(request);
		var entry = ledger(request.getBookingId());
		validateLedger(entry, quantities.toString());
		if ("RELEASED".equals(entry.get("state")))
			return;
		for (var item : quantities.entrySet()) {
			TicketCategory category = loadCategory(item.getKey());
			int restored = Math.addExact(category.getAvailableQuantity(), item.getValue());
			if (restored > category.getTotalQuantity())
				throw new IllegalStateException("Inventory would exceed total capacity");
			category.setAvailableQuantity(restored);
			ticketCategoryRepository.save(category);
		}
		jdbc.update("UPDATE inventory_reservations SET state = 'RELEASED' WHERE booking_id = ?",
				request.getBookingId());
	}

	@Transactional
	public void abandon(InventoryRequest request) {
		validateRequest(request);
		Map<UUID, Integer> quantities = quantities(request);
		// A tombstone prevents a delayed reserve from creating an orphaned hold.
		int tombstone = jdbc.update("""
				INSERT INTO inventory_reservations (booking_id, items_signature, state, reserved_at)
				VALUES (?, ?, 'RELEASED', CURRENT_TIMESTAMP) ON CONFLICT (booking_id) DO NOTHING
				""", request.getBookingId(), quantities.toString());
		if (tombstone == 1)
			return;
		release(request);
	}

	private Map<String, Object> ledger(UUID id) {
		var rows = jdbc.queryForList(
				"SELECT items_signature, state FROM inventory_reservations WHERE booking_id = ? FOR UPDATE", id);
		if (rows.isEmpty())
			throw new IllegalArgumentException("Reservation not found; inventory was not released");
		return rows.get(0);
	}

	@Transactional(readOnly = true)
	public ReservationStatus status(UUID id) {
		var rows = jdbc.query("SELECT state, reserved_at FROM inventory_reservations WHERE booking_id = ?",
				(rs, row) -> new ReservationStatus(rs.getString("state"), rs.getTimestamp("reserved_at").toInstant()),
				id);
		if (rows.isEmpty())
			throw new TicketCategoryNotFoundException(id);
		return rows.get(0);
	}

	private void validateLedger(Map<String, Object> entry, String signature) {
		if (!signature.equals(entry.get("items_signature")))
			throw new IllegalArgumentException("Reservation items do not match");
	}

	private Map<UUID, Integer> quantities(InventoryRequest request) {
		Map<UUID, Integer> result = new TreeMap<>();
		for (InventoryItemRequest item : request.getItems())
			result.merge(item.getTicketCategoryId(), item.getQuantity(), Math::addExact);
		return result;
	}

	private TicketCategory loadCategory(UUID categoryId) {
		return ticketCategoryRepository.findLockedById(categoryId)
			.orElseThrow(() -> new TicketCategoryNotFoundException(categoryId));
	}

	private void validateRequest(InventoryRequest request) {
		if (request.getBookingId() == null) {
			throw new IllegalArgumentException("bookingId is required");
		}
		if (request.getItems() == null || request.getItems().isEmpty()) {
			throw new IllegalArgumentException("items must not be empty");
		}
		for (InventoryItemRequest item : request.getItems()) {
			if (item.getTicketCategoryId() == null || item.getQuantity() == null || item.getQuantity() < 1) {
				throw new IllegalArgumentException("Each item requires ticketCategoryId and quantity >= 1");
			}
		}
	}

}
