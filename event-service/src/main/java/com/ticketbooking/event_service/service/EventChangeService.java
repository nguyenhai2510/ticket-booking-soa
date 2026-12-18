package com.ticketbooking.event_service.service;

import com.ticketbooking.event_service.entity.Event;
import com.ticketbooking.event_service.repository.EventRepository;
import com.ticketbooking.event_service.repository.TicketCategoryRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventChangeService {

	public record ChangeRequest(Integer version, boolean confirmed, String reason, LocalDateTime eventDate,
			LocalDateTime eventEndAt, String location, String mapUrl) {
	}

	private final EventRepository events;

	private final TicketCategoryRepository categories;

	private final JdbcTemplate db;

	public EventChangeService(EventRepository events, TicketCategoryRepository categories, JdbcTemplate db) {
		this.events = events;
		this.categories = categories;
		this.db = db;
	}

	@Transactional
	public Event change(UUID id, UUID actor, ChangeRequest input, boolean cancel) {
		if (actor == null || !input.confirmed() || input.reason() == null || input.reason().isBlank()
				|| input.reason().length() > 1000)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirmation and reason are required");
		Event event = events.findLocked(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!"PUBLISHED".equals(event.getPublicationStatus()) || input.version() == null
				|| !input.version().equals(event.getVersion()))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Event changed or cannot be modified");
		var previousDate = event.getEventDate();
		var previousEnd = event.getEventEndAt();
		var previousLocation = event.getLocation();
		var previousMap = event.getMapUrl();
		if (!cancel) {
			if (input.eventDate() == null || input.eventEndAt() == null
					|| !input.eventEndAt().isAfter(input.eventDate()) || input.location() == null
					|| input.location().isBlank() || input.location().length() > 255
					|| input.mapUrl() != null && input.mapUrl().length() > 255 || event.getSalesEndAt() == null
					|| event.getSalesEndAt()
						.isAfter(input.eventDate().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant()))
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event schedule or location");
			if (Objects.equals(previousDate, input.eventDate())
					&& Objects.equals(event.getEventEndAt(), input.eventEndAt())
					&& Objects.equals(previousLocation, input.location())
					&& Objects.equals(event.getMapUrl(), input.mapUrl()))
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No changes");
		}
		// Use the same deterministic category lock order as inventory reserve/release.
		// This establishes whether a hold happened before or after a cancellation.
		var categoryIds = db.queryForList("SELECT id FROM ticket_categories WHERE event_id=?", UUID.class, id)
			.stream()
			.sorted()
			.toList();
		for (UUID categoryId : categoryIds)
			categories.findLockedById(categoryId).orElseThrow();
		if (cancel) {
			event.setPublicationStatus("CANCELLED");
			event.setCancelledAt(Instant.now());
		}
		else {
			event.setEventDate(input.eventDate());
			event.setEventEndAt(input.eventEndAt());
			event.setLocation(input.location().trim());
			event.setMapUrl(input.mapUrl());
		}
		event.setDraftRevision(event.getDraftRevision() + 1);
		events.saveAndFlush(event);
		db.update(
				"""
						INSERT INTO event_changes(id,event_id,actor_id,kind,reason,old_event_date,new_event_date,old_event_end_at,new_event_end_at,old_location,new_location,old_map_url,new_map_url,event_title)
						VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
						""",
				UUID.randomUUID(), id, actor, cancel ? "CANCELLED" : "UPDATED", input.reason().trim(), previousDate,
				event.getEventDate(), previousEnd, event.getEventEndAt(), previousLocation, event.getLocation(),
				previousMap, event.getMapUrl(), event.getTitle());
		return event;
	}

}
