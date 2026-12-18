// src/main/java/com/ticketbooking/event_service/controller/EventController.java
package com.ticketbooking.event_service.controller;

import com.ticketbooking.event_service.entity.Event;
import com.ticketbooking.event_service.service.EventService;
import com.ticketbooking.event_service.service.EventDraftService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/events")
public class EventController {

	private final EventService eventService;

	private final EventDraftService drafts;

	public EventController(EventService eventService, EventDraftService drafts) {
		this.eventService = eventService;
		this.drafts = drafts;
	}

	@PostMapping
	public ResponseEntity<Event> createEvent(@RequestBody Event event) {
		Event savedEvent = drafts.create(event);
		return ResponseEntity.status(HttpStatus.CREATED).body(savedEvent);
	}

	@GetMapping
	public ResponseEntity<List<Event>> getAllEvents() {
		return ResponseEntity.ok(eventService.getAllEvents());
	}

	@GetMapping("/{id}")
	public ResponseEntity<Event> getEventById(@PathVariable UUID id) {
		return ResponseEntity.ok(eventService.getEventById(id));
	}

	@PutMapping("/{id}")
	public ResponseEntity<Event> updateEvent(@PathVariable UUID id, @RequestBody Event event) {
		Event updatedEvent = drafts.update(id, event);
		return ResponseEntity.ok(updatedEvent);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteEvent(@PathVariable UUID id) {
		eventService.deleteEvent(id);
		return ResponseEntity.noContent().build();
	}

}
