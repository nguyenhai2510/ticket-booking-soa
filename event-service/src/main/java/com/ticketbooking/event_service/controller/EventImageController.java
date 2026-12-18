package com.ticketbooking.event_service.controller;

import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/events/images")
public class EventImageController {

	private final JdbcTemplate db;

	public EventImageController(JdbcTemplate db) {
		this.db = db;
	}

	@GetMapping("/{id}")
	public ResponseEntity<byte[]> get(@PathVariable UUID id) {
		var rows = db.query(
				"SELECT data FROM event_images WHERE id=? AND EXISTS (SELECT 1 FROM events WHERE publication_status IN ('PUBLISHED','CANCELLED') AND image_url=?)",
				(rs, n) -> rs.getBytes(1), id, "/api/events/images/" + id);
		if (rows.isEmpty())
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.contentType(MediaType.IMAGE_PNG)
			.body(rows.get(0));
	}

}
