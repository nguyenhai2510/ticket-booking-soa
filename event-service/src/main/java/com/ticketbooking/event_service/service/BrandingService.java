package com.ticketbooking.event_service.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BrandingService {

	private final JdbcTemplate db;

	public BrandingService(JdbcTemplate db) {
		this.db = db;
	}

	public record Settings(String siteName, String primaryColor, String contactEmail, String contactPhone,
			String address, String facebookUrl, String instagramUrl, String privacyPolicy, String termsPolicy,
			long version, boolean confirmed, boolean removeLogo, boolean removeFavicon) {
	}

	public Map<String, Object> get() {
		return db.queryForMap(
				"""
						SELECT site_name AS "siteName",primary_color AS "primaryColor",contact_email AS "contactEmail",
						contact_phone AS "contactPhone",address,facebook_url AS "facebookUrl",instagram_url AS "instagramUrl",
						privacy_policy AS "privacyPolicy",terms_policy AS "termsPolicy",version,updated_by AS "updatedBy",updated_at AS "updatedAt",
						(logo IS NOT NULL) AS "hasLogo",(favicon IS NOT NULL) AS "hasFavicon" FROM site_branding WHERE id=1
						""");
	}

	public byte[] image(String kind) {
		if (!kind.equals("logo") && !kind.equals("favicon"))
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		byte[] bytes = db.queryForObject("SELECT " + kind + " FROM site_branding WHERE id=1", byte[].class);
		if (bytes == null)
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		return bytes;
	}

	@Transactional
	public Map<String, Object> save(Settings s, MultipartFile logo, MultipartFile favicon, UUID actor) {
		if (s == null || !s.confirmed() || actor == null)
			bad();
		String name = text(s.siteName(), 100);
		if (name.isBlank())
			bad();
		String color = text(s.primaryColor(), 7);
		if (!color.matches("#[0-9a-fA-F]{6}"))
			bad();
		String email = text(s.contactEmail(), 254);
		if (!email.isEmpty() && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))
			bad();
		String phone = text(s.contactPhone(), 32), address = text(s.address(), 500);
		String facebook = url(s.facebookUrl()), instagram = url(s.instagramUrl());
		String privacy = text(s.privacyPolicy(), 50000), terms = text(s.termsPolicy(), 50000);
		byte[] logoBytes = imageBytes(logo), faviconBytes = imageBytes(favicon);
		int changed = db.update(
				"""
						UPDATE site_branding SET site_name=?,primary_color=?,contact_email=?,contact_phone=?,address=?,facebook_url=?,instagram_url=?,
						privacy_policy=?,terms_policy=?,logo=CASE WHEN ? THEN NULL WHEN ? THEN ? ELSE logo END,
						favicon=CASE WHEN ? THEN NULL WHEN ? THEN ? ELSE favicon END,
						updated_by=?,updated_at=CURRENT_TIMESTAMP,version=version+1 WHERE id=1 AND version=?
						""",
				name, color.toUpperCase(java.util.Locale.ROOT), email, phone, address, facebook, instagram, privacy,
				terms, s.removeLogo(), logoBytes != null, logoBytes, s.removeFavicon(), faviconBytes != null,
				faviconBytes, actor, s.version());
		if (changed != 1)
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Settings changed; reload");
		db.update("INSERT INTO site_branding_audit(version,actor_id) VALUES (?,?)", s.version() + 1, actor);
		return get();
	}

	private static void bad() {
		throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid branding settings");
	}

	private static String text(String value, int max) {
		String s = value == null ? "" : value.strip();
		if (s.length() > max || s.indexOf('\0') >= 0)
			bad();
		return s;
	}

	private static String url(String value) {
		String s = text(value, 2048);
		if (s.isEmpty())
			return s;
		try {
			URI u = URI.create(s);
			if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null)
				bad();
		}
		catch (IllegalArgumentException e) {
			bad();
		}
		return s;
	}

	private static byte[] imageBytes(MultipartFile file) {
		if (file == null || file.isEmpty())
			return null;
		if (file.getSize() > 5_000_000) {
			bad();
			return null;
		}
		try (var in = ImageIO.createImageInputStream(file.getInputStream())) {
			var readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) {
				bad();
				return null;
			}
			var reader = readers.next();
			try {
				reader.setInput(in, true, true);
				if ((long) reader.getWidth(0) * reader.getHeight(0) > 4_000_000) {
					bad();
					return null;
				}
				BufferedImage image = reader.read(0);
				var out = new ByteArrayOutputStream();
				if (image == null || !ImageIO.write(image, "png", out) || out.size() > 8_000_000) {
					bad();
					return null;
				}
				return out.toByteArray();
			}
			finally {
				reader.dispose();
			}
		}
		catch (java.io.IOException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image");
		}
	}

}
