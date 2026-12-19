package com.ticketbooking.event_service.controller;

import com.ticketbooking.event_service.service.BrandingService;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events/branding")
public class BrandingPublicController {

	private final BrandingService branding;

	private final org.springframework.jdbc.core.JdbcTemplate db;

	public BrandingPublicController(BrandingService branding, org.springframework.jdbc.core.JdbcTemplate db) {
		this.branding = branding;
		this.db = db;
	}

	@GetMapping
	public ResponseEntity<Map<String, Object>> get() {
		var settings = new java.util.LinkedHashMap<>(branding.get());
		settings.remove("updatedBy");
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(settings);
	}

	@GetMapping("/images/{kind}")
	public ResponseEntity<byte[]> image(@PathVariable String kind) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.contentType(MediaType.IMAGE_PNG)
			.body(branding.image(kind));
	}

	@GetMapping("/banners")
	public ResponseEntity<java.util.List<Map<String, Object>>> banners() {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(db.queryForList(
					"""
							SELECT id,title,image_url AS "imageUrl",link_url AS "linkUrl",display_order AS "displayOrder",is_active AS "isActive"
							FROM site_banners WHERE is_active=true ORDER BY display_order,id
							"""));
	}

}
