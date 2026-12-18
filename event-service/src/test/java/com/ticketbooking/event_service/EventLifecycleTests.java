package com.ticketbooking.event_service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ticketbooking.event_service.entity.Event;
import com.ticketbooking.event_service.entity.TicketCategory;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventLifecycleTests {

	@Test
	void derivesStatusFromPublicationSalesWindowAndLiveInventory() {
		Instant now = Instant.parse("2030-01-01T00:00:00Z");
		Event event = new Event();
		TicketCategory ticket = new TicketCategory();
		ticket.setAvailableQuantity(1);
		event.setTicketCategories(List.of(ticket));
		event.setEventDate(LocalDateTime.parse("2030-01-02T07:00:00"));
		event.setEventEndAt(LocalDateTime.parse("2030-01-02T08:00:00"));
		event.setSalesStartAt(now.plusSeconds(1));
		event.setSalesEndAt(now.plusSeconds(60));
		assertEquals("DRAFT", event.lifecycleStatus(now));
		event.setPublicationStatus("PUBLISHED");
		assertEquals("UPCOMING", event.lifecycleStatus(now));
		assertEquals("ON_SALE", event.lifecycleStatus(now.plusSeconds(1)));
		ticket.setAvailableQuantity(0);
		assertEquals("SOLD_OUT", event.lifecycleStatus(now.plusSeconds(1)));
		ticket.setAvailableQuantity(1);
		assertEquals("ON_SALE", event.lifecycleStatus(now.plusSeconds(1)));
		assertEquals("CLOSED", event.lifecycleStatus(now.plusSeconds(60)));
		assertEquals("CLOSED", event.lifecycleStatus(now.plusSeconds(86400)));
		assertEquals("COMPLETED", event.lifecycleStatus(now.plusSeconds(90000)));
		event.setPublicationStatus("CANCELLED");
		assertEquals("CANCELLED", event.lifecycleStatus(now.plusSeconds(86400)));
	}

}
