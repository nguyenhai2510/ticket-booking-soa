-- Apply to db_event before deploying the Event entity with schema validation enabled.
ALTER TABLE events ADD COLUMN IF NOT EXISTS max_tickets_per_order integer;
UPDATE events SET max_tickets_per_order = 10 WHERE max_tickets_per_order IS NULL;
ALTER TABLE events ALTER COLUMN max_tickets_per_order SET DEFAULT 10;
ALTER TABLE events ALTER COLUMN max_tickets_per_order SET NOT NULL;
ALTER TABLE events ADD COLUMN IF NOT EXISTS sales_start_at timestamp with time zone;
ALTER TABLE events ADD COLUMN IF NOT EXISTS sales_end_at timestamp with time zone;
