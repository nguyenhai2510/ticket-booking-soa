package com.ticketbooking.event_service.controller;

import com.ticketbooking.event_service.dto.InventoryRequest;
import com.ticketbooking.event_service.service.InventoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

	private final InventoryService inventoryService;

	private final org.springframework.jdbc.core.JdbcTemplate db;

	public InventoryController(InventoryService inventoryService, org.springframework.jdbc.core.JdbcTemplate db) {
		this.inventoryService = inventoryService;
		this.db = db;
	}

	public record EventState(String publicationStatus, java.time.Instant cancelledAt) {
	}

	public record Change(UUID id, UUID eventId, String kind, String reason, String title,
			java.time.LocalDateTime oldDate, java.time.LocalDateTime newDate, java.time.LocalDateTime oldEnd,
			java.time.LocalDateTime newEnd, String oldLocation, String newLocation, String oldMapUrl,
			String newMapUrl) {
	}

	@GetMapping("/events/{id}/state")
	public EventState eventState(@PathVariable UUID id) {
		var rows = db.query("SELECT publication_status,cancelled_at FROM events WHERE id=?", (rs, n) -> {
			var cancelled = rs.getTimestamp("cancelled_at");
			return new EventState(rs.getString("publication_status"), cancelled == null ? null : cancelled.toInstant());
		}, id);
		if (rows.isEmpty())
			throw new org.springframework.web.server.ResponseStatusException(
					org.springframework.http.HttpStatus.NOT_FOUND);
		return rows.get(0);
	}

	@GetMapping("/changes")
	public java.util.List<Change> pendingChanges() {
		return db.query("SELECT * FROM event_changes WHERE delivered_at IS NULL ORDER BY created_at,id LIMIT 100",
				(rs, n) -> new Change(rs.getObject("id", UUID.class), rs.getObject("event_id", UUID.class),
						rs.getString("kind"), rs.getString("reason"), rs.getString("event_title"),
						rs.getObject("old_event_date", java.time.LocalDateTime.class),
						rs.getObject("new_event_date", java.time.LocalDateTime.class),
						rs.getObject("old_event_end_at", java.time.LocalDateTime.class),
						rs.getObject("new_event_end_at", java.time.LocalDateTime.class), rs.getString("old_location"),
						rs.getString("new_location"), rs.getString("old_map_url"), rs.getString("new_map_url")));
	}

	@PostMapping("/changes/{id}/ack")
	public void acknowledge(@PathVariable UUID id) {
		db.update("UPDATE event_changes SET delivered_at=COALESCE(delivered_at,CURRENT_TIMESTAMP) WHERE id=?", id);
	}

	@PostMapping("/reserve")
	public ResponseEntity<Void> reserve(@RequestBody InventoryRequest request) {
		inventoryService.reserve(request);
		return ResponseEntity.ok().build();
	}

	@PostMapping("/release")
	public ResponseEntity<Void> release(@RequestBody InventoryRequest request) {
		inventoryService.release(request);
		return ResponseEntity.ok().build();
	}

	@GetMapping("/{bookingId}")
	public InventoryService.ReservationStatus status(@PathVariable UUID bookingId) {
		return inventoryService.status(bookingId);
	}

	@PostMapping("/abandon")
	public ResponseEntity<Void> abandon(@RequestBody InventoryRequest request) {
		inventoryService.abandon(request);
		return ResponseEntity.ok().build();
	}

}
