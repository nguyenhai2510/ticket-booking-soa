package com.ticketbooking.event_service;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Runs against an isolated, uniquely named schema, never the application's tables. */
@EnabledIfEnvironmentVariable(named = "EVENTPASS_RUN_DEMO_TEST", matches = "true")
class DemoSeedIntegrationTests {

	@Test
	void seedIsRepeatablePreservesExistingDataAndRollsBackOnCollision() throws Exception {
		String schema = "demo_test_" + UUID.randomUUID().toString().replace("-", "");
		String seed = Files.readString(Path.of("demo/seed.sql"));
		String migration = Files.readString(Path.of("migrations/2026-12-20-demo-dataset.sql"));
		try (var c = DriverManager.getConnection(System.getenv("SPRING_DATASOURCE_URL"),
				System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME", "postgres"),
				System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD", "123456")); var s = c.createStatement()) {
			try {
				s.execute("CREATE SCHEMA " + schema);
				s.execute("SET search_path TO " + schema);
				s.execute("CREATE TABLE events (LIKE public.events INCLUDING ALL)");
				s.execute("CREATE TABLE ticket_categories (LIKE public.ticket_categories INCLUDING ALL)");
				s.execute(migration);
				s.execute(migration);
				s.execute(
						"INSERT INTO events(id,title,version,max_tickets_per_order,publication_status,dataset) VALUES ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa','Real',0,5,'PUBLISHED','REAL')");
				s.execute(seed);
				assertEquals(9, count(s, "SELECT count(*) FROM events"));
				assertEquals(7, count(s, "SELECT count(*) FROM events WHERE dataset='DEMO'"));
				assertEquals(1, count(s,
						"SELECT count(*) FROM events WHERE demo_seed_key='upcoming' AND sales_start_at>CURRENT_TIMESTAMP"));
				assertEquals(2, count(s,
						"SELECT count(*) FROM events WHERE demo_seed_key IN ('on-sale','sold-out') AND sales_start_at<CURRENT_TIMESTAMP AND sales_end_at>CURRENT_TIMESTAMP AND event_date>(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')"));
				assertEquals(1, count(s,
						"SELECT count(*) FROM events WHERE demo_seed_key='closed' AND sales_end_at<CURRENT_TIMESTAMP AND event_date>(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')"));
				assertEquals(1, count(s,
						"SELECT count(*) FROM events WHERE demo_seed_key='completed' AND event_end_at<(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')"));
				assertEquals(1, count(s,
						"SELECT count(*) FROM events WHERE demo_seed_key='cancelled' AND publication_status='CANCELLED'"));
				assertEquals(1, count(s,
						"SELECT count(*) FROM events WHERE dataset='ACCEPTANCE' AND publication_status='DRAFT'"));
				assertEquals(1, count(s,
						"SELECT count(*) FROM ticket_categories WHERE total_quantity=0 AND available_quantity=0"));
				s.execute("UPDATE events SET title='Edited' WHERE demo_seed_key='on-sale'");
				s.execute(
						"UPDATE ticket_categories SET available_quantity=75 WHERE event_id='10400000-0000-4000-8000-000000000003'");
				s.execute(seed);
				assertEquals(9, count(s, "SELECT count(*) FROM events"));
				assertEquals(1, count(s, "SELECT count(*) FROM events WHERE title='Real' AND dataset='REAL'"));
				assertEquals(1,
						count(s, "SELECT count(*) FROM events WHERE title='Edited' AND demo_seed_key='on-sale'"));
				assertEquals(75, count(s,
						"SELECT available_quantity FROM ticket_categories WHERE event_id='10400000-0000-4000-8000-000000000003'"));
				// Simulate a foreign row occupying the last fixture ID: the whole seed
				// must fail.
				s.execute("DELETE FROM ticket_categories WHERE event_id='10400000-0000-4000-8000-000000000008'");
				s.execute("DELETE FROM events WHERE demo_seed_key='acceptance'");
				s.execute("DELETE FROM ticket_categories WHERE event_id='10400000-0000-4000-8000-000000000001'");
				s.execute("DELETE FROM events WHERE demo_seed_key='draft'");
				s.execute(
						"INSERT INTO events(id,title,version,max_tickets_per_order,publication_status,dataset) VALUES ('10400000-0000-4000-8000-000000000008','Foreign',0,5,'DRAFT','REAL')");
				assertThrows(java.sql.SQLException.class, () -> s.execute(seed));
				s.execute("ROLLBACK");
				assertEquals(0, count(s, "SELECT count(*) FROM events WHERE demo_seed_key='draft'"));
				assertEquals(1, count(s, "SELECT count(*) FROM events WHERE title='Foreign' AND dataset='REAL'"));
			}
			finally {
				s.execute("ROLLBACK");
				s.execute("SET search_path TO public");
				s.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
			}
		}
	}

	private int count(java.sql.Statement s, String sql) throws Exception {
		try (var rows = s.executeQuery(sql)) {
			rows.next();
			return rows.getInt(1);
		}
	}

}
