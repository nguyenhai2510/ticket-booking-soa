package com.ticketbooking.event_service.service;

import com.ticketbooking.event_service.entity.Event;
import com.ticketbooking.event_service.entity.TicketCategory;
import com.ticketbooking.event_service.repository.EventRepository;
import com.ticketbooking.event_service.repository.TicketCategoryRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventDraftService {

	private final EventRepository events;

	private final TicketCategoryRepository categories;

	public EventDraftService(EventRepository events, TicketCategoryRepository categories) {
		this.events = events;
		this.categories = categories;
	}

	@Transactional
	public TicketCategory updateCapacity(UUID eventId, UUID categoryId, Integer total) {
		if (total == null || total < 0)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Capacity cannot be negative");
		// Inventory reservations and releases lock this same row before changing
		// availability.
		var category = categories.findLockedById(categoryId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!category.getEvent().getId().equals(eventId))
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		if (!"PUBLISHED".equals(category.getEvent().getPublicationStatus()))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only published events may adjust capacity");
		int committed = category.getTotalQuantity() - category.getAvailableQuantity();
		if (total < committed)
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Capacity is below held and issued tickets");
		category.setTotalQuantity(total);
		category.setAvailableQuantity(total - committed);
		return categories.saveAndFlush(category);
	}

	@Transactional(readOnly = true)
	public List<Event> list() {
		return events.findAllWithCategories();
	}

	@Transactional(readOnly = true)
	public Event get(UUID id) {
		return events.findByIdWithCategories(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	@Transactional
	public Event create(Event input) {
		var draft = new Event();
		draft.setMaxTicketsPerOrder(10);
		copy(input, draft);
		return events.saveAndFlush(draft);
	}

	@Transactional
	public Event update(UUID id, Event input) {
		var draft = lockedDraft(id);
		if (input.getVersion() == null || !input.getVersion().equals(draft.getVersion()))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft has changed; reload before saving");
		copy(input, draft);
		draft.setDraftRevision(draft.getDraftRevision() + 1);
		return events.saveAndFlush(draft);
	}

	@Transactional
	public Event publish(UUID id) {
		var draft = lockedDraft(id);
		if (blank(draft.getTitle()) || blank(draft.getLocation()) || draft.getEventDate() == null
				|| draft.getEventEndAt() == null || !draft.getEventEndAt().isAfter(draft.getEventDate())
				|| blank(draft.getCategory()) || blank(draft.getDescription()) || draft.getSalesStartAt() == null
				|| draft.getSalesEndAt() == null || !draft.getSalesStartAt().isBefore(draft.getSalesEndAt())
				|| draft.getSalesEndAt()
					.isAfter(draft.getEventDate().atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toInstant())
				|| draft.getTicketCategories().isEmpty() || draft.getMaxTicketsPerOrder() == null
				|| draft.getMaxTicketsPerOrder() < 1)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Complete event information, ticket categories and sales window before publishing");
		validateCategories(draft.getTicketCategories());
		for (var item : draft.getTicketCategories())
			item.setAvailableQuantity(item.getTotalQuantity());
		draft.setPublicationStatus("PUBLISHED");
		return events.saveAndFlush(draft);
	}

	private Event lockedDraft(UUID id) {
		var event = events.findLocked(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!"DRAFT".equals(event.getPublicationStatus()))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only drafts may be changed");
		return event;
	}

	private void copy(Event input, Event draft) {
		List<TicketCategory> categories = input.getTicketCategories();
		if (categories != null)
			validateCategories(categories);
		if (input.getMaxTicketsPerOrder() != null
				&& (input.getMaxTicketsPerOrder() < 1 || input.getMaxTicketsPerOrder() > 1000))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid order limit");
		draft.setTitle(input.getTitle());
		draft.setDescription(input.getDescription());
		draft.setLocation(input.getLocation());
		draft.setEventDate(input.getEventDate());
		draft.setEventEndAt(input.getEventEndAt());
		draft.setImageUrl(input.getImageUrl());
		draft.setCategory(input.getCategory());
		draft.setMapUrl(input.getMapUrl());
		draft.setContactInfo(input.getContactInfo());
		draft.setTerms(input.getTerms());
		draft.setFeatured(Boolean.TRUE.equals(input.getFeatured()));
		draft.setSalesStartAt(input.getSalesStartAt());
		draft.setSalesEndAt(input.getSalesEndAt());
		draft.setMaxTicketsPerOrder(input.getMaxTicketsPerOrder() == null ? 10 : input.getMaxTicketsPerOrder());
		if (categories != null) {
			draft.getTicketCategories().clear();
			for (var source : categories) {
				var item = new TicketCategory();
				item.setName(source.getName());
				item.setPrice(source.getPrice());
				item.setTotalQuantity(source.getTotalQuantity());
				item.setAvailableQuantity(source.getTotalQuantity());
				item.setBenefits(source.getBenefits());
				item.setEvent(draft);
				draft.getTicketCategories().add(item);
			}
		}
	}

	private void validateCategories(List<TicketCategory> categories) {
		for (var item : categories) {
			if (item == null || blank(item.getName()) || item.getPrice() == null || item.getPrice().signum() <= 0
					|| item.getPrice().scale() > 2 || item.getTotalQuantity() == null || item.getTotalQuantity() < 1)
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Ticket categories require a name, positive price and quantity");
		}
	}

	private static boolean blank(String value) {
		return value == null || value.isBlank();
	}

}
