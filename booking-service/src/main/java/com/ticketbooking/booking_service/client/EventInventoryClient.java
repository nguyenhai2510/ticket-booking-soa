package com.ticketbooking.booking_service.client;

import com.ticketbooking.booking_service.client.dto.InventoryRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.UUID;
import java.time.Instant;

/**
 * Internal inventory API on event-service (Task 3a). Client wired in Task 2.
 */
@FeignClient(name = "event-service", contextId = "eventInventoryClient",configuration=EventInventoryClient.InventoryAuth.class)
public interface EventInventoryClient {
record ReservationStatus(String state, Instant reservedAt) {}
record EventState(String publicationStatus, Instant cancelledAt) {}
record Change(UUID id, UUID eventId, String kind, String reason, String title,
		java.time.LocalDateTime oldDate, java.time.LocalDateTime newDate, java.time.LocalDateTime oldEnd, java.time.LocalDateTime newEnd, String oldLocation, String newLocation, String oldMapUrl, String newMapUrl) {}
class InventoryAuth{
@org.springframework.context.annotation.Bean
feign.RequestInterceptor internalKey(@org.springframework.beans.factory.annotation.Value("${eventpass.inventory.key:}")String key){
return template->template.header("X-Inventory-Key",key);
}
}

	@PostMapping("/api/inventory/reserve")
	void reserve(@RequestBody InventoryRequest request);

	@PostMapping("/api/inventory/release")
	void release(@RequestBody InventoryRequest request);

	@PostMapping("/api/inventory/abandon")
	void abandon(@RequestBody InventoryRequest request);

	@GetMapping("/api/inventory/{bookingId}")
	ReservationStatus status(@PathVariable UUID bookingId);

	@GetMapping("/api/inventory/events/{id}/state")
	EventState eventState(@PathVariable UUID id);

	@GetMapping("/api/inventory/changes")
	java.util.List<Change> pendingChanges();

	@PostMapping("/api/inventory/changes/{id}/ack")
	void acknowledgeChange(@PathVariable UUID id);

}
