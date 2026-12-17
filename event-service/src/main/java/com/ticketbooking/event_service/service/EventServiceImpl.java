// src/main/java/com/ticketbooking/event_service/service/EventServiceImpl.java
package com.ticketbooking.event_service.service;

import com.ticketbooking.event_service.entity.Event;
import com.ticketbooking.event_service.entity.TicketCategory;
import com.ticketbooking.event_service.repository.EventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class EventServiceImpl implements EventService {

	private final EventRepository eventRepository;

	public EventServiceImpl(EventRepository eventRepository) {
		this.eventRepository = eventRepository;
	}

	@Override
	@Transactional
	public Event createEvent(Event event) {
		validateSalesWindow(event);
		if (event.getMaxTicketsPerOrder() == null) {
			event.setMaxTicketsPerOrder(10);
		}
		validateTicketLimit(event.getMaxTicketsPerOrder());
		// CRITICAL: Set ngược quan hệ event vào từng ticketCategory để foreign key không
		// bị null
		if (event.getTicketCategories() != null && !event.getTicketCategories().isEmpty()) {
			for (TicketCategory ticketCategory : event.getTicketCategories()) {
				ticketCategory.setEvent(event);
				if (ticketCategory.getAvailableQuantity() == null && ticketCategory.getTotalQuantity() != null) {
					ticketCategory.setAvailableQuantity(ticketCategory.getTotalQuantity());
				}
			}
		}
		return eventRepository.save(event);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Event> getAllEvents() {
		return eventRepository.findAllWithCategories();
	}

	@Override
	@Transactional(readOnly = true)
	public Event getEventById(UUID id) {
		return eventRepository.findByIdWithCategories(id)
			.orElseThrow(() -> new RuntimeException("Event not found with id: " + id));
	}

	@Override
	@Transactional
	public Event updateEvent(UUID id, Event updatedEvent) {
		Event existingEvent = eventRepository.findById(id)
			.orElseThrow(() -> new RuntimeException("Event not found with id: " + id));
		existingEvent.setTitle(updatedEvent.getTitle());
		existingEvent.setDescription(updatedEvent.getDescription());
		existingEvent.setLocation(updatedEvent.getLocation());
		existingEvent.setEventDate(updatedEvent.getEventDate());
		existingEvent.setImageUrl(updatedEvent.getImageUrl());
		if (updatedEvent.getSalesStartAt() != null || updatedEvent.getSalesEndAt() != null) {
			validateSalesWindow(updatedEvent);
			existingEvent.setSalesStartAt(updatedEvent.getSalesStartAt());
			existingEvent.setSalesEndAt(updatedEvent.getSalesEndAt());
		}
		if (updatedEvent.getMaxTicketsPerOrder() != null) {
			validateTicketLimit(updatedEvent.getMaxTicketsPerOrder());
			existingEvent.setMaxTicketsPerOrder(updatedEvent.getMaxTicketsPerOrder());
		}
		return eventRepository.save(existingEvent);
	}

	private void validateTicketLimit(Integer limit) {
		if (limit == null || limit < 1) {
			throw new IllegalArgumentException("maxTicketsPerOrder must be positive");
		}
	}

	private void validateSalesWindow(Event event) {
		if ((event.getSalesStartAt() == null) != (event.getSalesEndAt() == null)
				|| (event.getSalesStartAt() != null && !event.getSalesStartAt().isBefore(event.getSalesEndAt()))) {
			throw new IllegalArgumentException("Sales window must contain a start before its end");
		}
	}

	@Override
	@Transactional
	public void deleteEvent(UUID id) {
		if (!eventRepository.existsById(id)) {
			throw new RuntimeException("Event not found with id: " + id);
		}
		eventRepository.deleteById(id);
	}

}
