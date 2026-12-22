package com.ticketbooking.event_service.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class InventorySchemaGuard {

	@Bean
	ApplicationRunner verifyInventoryLedger(JdbcTemplate jdbc) {
		return args -> {
			String table = jdbc.queryForObject("SELECT to_regclass('inventory_reservations')::text", String.class);
			if (table == null)
				throw new IllegalStateException("Missing inventory migration 2026-12-18-inventory-ledger.sql");
			if (jdbc.queryForObject(
					"SELECT count(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='events' AND column_name='publication_status'",
					Integer.class) != 1
					|| jdbc.queryForObject("SELECT to_regclass('event_images')::text", String.class) == null)
				throw new IllegalStateException("Missing event migration 2026-12-20-event-drafts.sql");
			if (jdbc.queryForObject("SELECT to_regclass('event_changes')::text", String.class) == null || jdbc
				.queryForObject(
						"SELECT count(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='events' AND column_name IN ('event_end_at','cancelled_at')",
						Integer.class) != 2)
				throw new IllegalStateException("Missing event migration 2026-12-20-event-lifecycle.sql");
			if (jdbc.queryForObject(
					"SELECT count(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='events' AND column_name IN ('dataset','demo_seed_key')",
					Integer.class) != 2)
				throw new IllegalStateException("Missing event migration 2026-12-20-demo-dataset.sql");
			if (jdbc.queryForObject("SELECT to_regclass('site_branding')::text", String.class) == null
					|| jdbc.queryForObject("SELECT to_regclass('site_branding_audit')::text", String.class) == null
					|| jdbc.queryForObject("SELECT to_regclass('site_banners')::text", String.class) == null)
				throw new IllegalStateException("Missing event migration 2026-12-21-branding.sql");
			if (jdbc.queryForObject("SELECT count(*) FROM site_branding WHERE id=1", Integer.class) != 1)
				throw new IllegalStateException("Missing default site branding row");
		};
	}

}
