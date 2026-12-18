package com.ticketbooking.booking_service.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class BookingSchemaGuard {

	@Bean
	ApplicationRunner verifyActiveBookingIndex(JdbcTemplate jdbc) {
		return args -> {
			Integer count = jdbc.queryForObject("""
					SELECT count(*) FROM pg_indexes
					WHERE schemaname = current_schema() AND tablename = 'bookings'
					AND indexname = 'uq_bookings_active_user_event'
					""", Integer.class);
			if (count == null || count != 1) {
				throw new IllegalStateException("Missing booking migration 2026-12-17-active-booking.sql");
			}
			if (jdbc.queryForObject("SELECT to_regclass('sepay_transactions')::text", String.class) == null) {
				throw new IllegalStateException("Missing booking migration 2026-12-18-sepay-transactions.sql");
			}
			if ((jdbc.queryForObject("SELECT to_regclass('reconciliation_actions')::text",
					String.class) == null
					|| jdbc.queryForObject(
							"SELECT count(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sepay_transactions' AND column_name IN ('approval_admin_id','approval_reason','recovery_attempted_at')",
							Integer.class) != 3)) {
				throw new IllegalStateException("Missing booking migration 2026-12-18-reconciliation.sql");
			}
			if (jdbc.queryForObject("SELECT to_regclass('issued_tickets')::text", String.class) == null || jdbc
				.queryForObject(
						"SELECT count(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='bookings' AND column_name='ticket_recovery_attempted_at'",
						Integer.class) != 1) {
				throw new IllegalStateException("Missing booking migration 2026-12-19-issued-tickets.sql");
			}
			if (jdbc.queryForObject("SELECT to_regclass('ticket_email_outbox')::text", String.class) == null) {
				throw new IllegalStateException("Missing booking migration 2026-12-19-ticket-email.sql");
			}
			if (jdbc.queryForObject("SELECT to_regclass('event_change_email_outbox')::text", String.class) == null
					|| jdbc.queryForObject("SELECT to_regclass('event_change_receipts')::text", String.class) == null)
				throw new IllegalStateException("Missing booking migration 2026-12-20-event-change-email.sql");
			if (jdbc.queryForObject("SELECT to_regclass('booking_admin_actions')::text", String.class) == null)
				throw new IllegalStateException("Missing booking migration 2026-12-20-admin-operations.sql");
			if (jdbc.queryForObject("SELECT count(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='bookings' AND column_name='dataset'", Integer.class) != 1)
				throw new IllegalStateException("Missing booking migration 2026-12-20-demo-dataset.sql");
		};
	}

}
