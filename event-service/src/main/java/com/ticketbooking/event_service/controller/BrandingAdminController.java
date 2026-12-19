package com.ticketbooking.event_service.controller;

import com.ticketbooking.event_service.service.BrandingService;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/events/admin/branding")
public class BrandingAdminController {

	private final BrandingService branding;

	private final JdbcTemplate db;

	public BrandingAdminController(BrandingService branding, JdbcTemplate db) {
		this.branding = branding;
		this.db = db;
	}

	@GetMapping
	public ResponseEntity<Map<String, Object>> get() {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(branding.get());
	}

	@PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public Map<String, Object> update(@RequestPart("settings") BrandingService.Settings settings,
			@RequestPart(value = "logo", required = false) MultipartFile logo,
			@RequestPart(value = "favicon", required = false) MultipartFile favicon, HttpServletRequest req) {
		return branding.save(settings, logo, favicon, (UUID) req.getAttribute("eventpass.userId"));
	}

	public record Banner(String title, String imageUrl, String linkUrl, int displayOrder, boolean isActive) {
	}

	@GetMapping("/banners")
	public java.util.List<Map<String, Object>> all() {
		return db.queryForList(
				"""
						SELECT id,title,image_url AS "imageUrl",link_url AS "linkUrl",display_order AS "displayOrder",is_active AS "isActive"
						FROM site_banners ORDER BY display_order,id
						""");
	}

	@PostMapping("/banners")
	@ResponseStatus(HttpStatus.CREATED)
	public Map<String, Object> create(@RequestBody Banner input, HttpServletRequest req) {
		UUID id = UUID.randomUUID();
		save(id, input, req, true);
		return one(id);
	}

	@PutMapping("/banners/{id}")
	public Map<String, Object> updateBanner(@PathVariable UUID id, @RequestBody Banner input, HttpServletRequest req) {
		save(id, input, req, false);
		return one(id);
	}

	@DeleteMapping("/banners/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable UUID id) {
		if (db.update("DELETE FROM site_banners WHERE id=?", id) == 0)
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
	}

	private Map<String, Object> one(UUID id) {
		return db.queryForMap(
				"""
						SELECT id,title,image_url AS "imageUrl",link_url AS "linkUrl",display_order AS "displayOrder",is_active AS "isActive" FROM site_banners WHERE id=?
						""",
				id);
	}

	private void save(UUID id, Banner b, HttpServletRequest req, boolean create) {
		if (b == null || b.title() == null || b.title().isBlank() || b.title().length() > 200
				|| !validUrl(b.imageUrl(), false) || !validUrl(b.linkUrl(), true) || b.displayOrder() < 0
				|| b.displayOrder() > 10000)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid banner");
		UUID actor = (UUID) req.getAttribute("eventpass.userId");
		if (create)
			db.update(
					"INSERT INTO site_banners(id,title,image_url,link_url,display_order,is_active,updated_by) VALUES (?,?,?,?,?,?,?)",
					id, b.title().strip(), b.imageUrl(), b.linkUrl(), b.displayOrder(), b.isActive(), actor);
		else if (db.update(
				"UPDATE site_banners SET title=?,image_url=?,link_url=?,display_order=?,is_active=?,updated_by=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",
				b.title().strip(), b.imageUrl(), b.linkUrl(), b.displayOrder(), b.isActive(), actor, id) == 0)
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
	}

	private static boolean validUrl(String s, boolean relative) {
		if (s == null || s.length() > 2048 || s.isBlank())
			return false;
		if (!relative && s.matches("/api/events/images/[0-9a-fA-F-]{36}"))
			return true;
		if (relative && s.startsWith("/") && !s.startsWith("//") && !s.contains("\\"))
			return true;
		try {
			var u = URI.create(s);
			return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null && u.getUserInfo() == null;
		}
		catch (IllegalArgumentException e) {
			return false;
		}
	}

}
