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
		};
	}

}
