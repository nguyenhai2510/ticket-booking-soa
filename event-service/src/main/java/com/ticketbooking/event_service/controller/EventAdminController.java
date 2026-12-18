package com.ticketbooking.event_service.controller;

import com.ticketbooking.event_service.entity.Event;
import com.ticketbooking.event_service.service.EventDraftService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/events/admin")
public class EventAdminController {

	private final EventDraftService drafts;

	private final JdbcTemplate db;

	private final com.ticketbooking.event_service.service.EventChangeService changes;

	public EventAdminController(EventDraftService drafts, JdbcTemplate db,
			com.ticketbooking.event_service.service.EventChangeService changes) {
		this.drafts = drafts;
		this.db = db;
		this.changes = changes;
	}

	@PutMapping("/{id}/schedule")
	public Event changeSchedule(@PathVariable UUID id,
			@RequestBody com.ticketbooking.event_service.service.EventChangeService.ChangeRequest input,
			jakarta.servlet.http.HttpServletRequest request) {
		return changes.change(id, (UUID) request.getAttribute("eventpass.userId"), input, false);
	}

	@PostMapping("/{id}/cancel")
	public Event cancel(@PathVariable UUID id,
			@RequestBody com.ticketbooking.event_service.service.EventChangeService.ChangeRequest input,
			jakarta.servlet.http.HttpServletRequest request) {
		return changes.change(id, (UUID) request.getAttribute("eventpass.userId"), input, true);
	}

	@GetMapping("/{id}/changes")
	public java.util.List<java.util.Map<String, Object>> history(@PathVariable UUID id) {
		return db.queryForList(
				"SELECT id,actor_id,kind,reason,old_event_date,new_event_date,old_event_end_at,new_event_end_at,old_location,new_location,old_map_url,new_map_url,created_at,delivered_at FROM event_changes WHERE event_id=? ORDER BY created_at DESC,id DESC",
				id);
	}

	@GetMapping
	public List<Event> list() {
		return drafts.list();
	}

	@GetMapping("/{id}")
	public Event get(@PathVariable UUID id) {
		return drafts.get(id);
	}

	@PostMapping("/drafts")
	@ResponseStatus(HttpStatus.CREATED)
	public Event create(@RequestBody Event input) {
		return drafts.create(input);
	}

	@PutMapping("/drafts/{id}")
	public Event update(@PathVariable UUID id, @RequestBody Event input) {
		return drafts.update(id, input);
	}

	@PostMapping("/drafts/{id}/publish")
	public Event publish(@PathVariable UUID id) {
		return drafts.publish(id);
	}

	public record CapacityRequest(Integer totalQuantity) {
	}

	@PutMapping("/{id}/categories/{categoryId}/capacity")
	public com.ticketbooking.event_service.entity.TicketCategory updateCapacity(@PathVariable UUID id,
			@PathVariable UUID categoryId, @RequestBody CapacityRequest request) {
		return drafts.updateCapacity(id, categoryId, request.totalQuantity());
	}

	@PostMapping(value = "/images", consumes = "multipart/form-data")
	@ResponseStatus(HttpStatus.CREATED)
	public java.util.Map<String, String> upload(@RequestParam("file") MultipartFile file) throws java.io.IOException {
		if (file.isEmpty() || file.getSize() > 5_000_000)
			throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Image must be at most 5 MB");
		try (var stream = javax.imageio.ImageIO.createImageInputStream(file.getInputStream())) {
			var readers = javax.imageio.ImageIO.getImageReaders(stream);
			if (!readers.hasNext())
				throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Invalid image");
			var reader = readers.next();
			try {
				reader.setInput(stream, true, true);
				if ((long) reader.getWidth(0) * reader.getHeight(0) > 16_000_000L)
					throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
							"Image dimensions too large");
				var image = reader.read(0);
				var out = new java.io.ByteArrayOutputStream();
				javax.imageio.ImageIO.write(image, "png", out);
				if (out.size() > 12_000_000)
					throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
							"Image too large");
				UUID id = UUID.randomUUID();
				db.update("INSERT INTO event_images(id, data) VALUES (?, ?)", id, out.toByteArray());
				return java.util.Map.of("imageUrl", "/api/events/images/" + id);
			}
			finally {
				reader.dispose();
			}
		}
	}

	@GetMapping("/images/{id}")
	public org.springframework.http.ResponseEntity<byte[]> previewImage(@PathVariable UUID id) {
		var rows = db.query("SELECT data FROM event_images WHERE id=?", (rs, n) -> rs.getBytes(1), id);
		if (rows.isEmpty())
			throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND);
		return org.springframework.http.ResponseEntity.ok()
			.cacheControl(org.springframework.http.CacheControl.noStore())
			.contentType(org.springframework.http.MediaType.IMAGE_PNG)
			.body(rows.get(0));
	}

}
