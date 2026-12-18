-- Existing events and transactions remain real. No demo data is inserted here.
ALTER TABLE events ADD COLUMN IF NOT EXISTS dataset varchar(20) NOT NULL DEFAULT 'REAL';
ALTER TABLE events ADD COLUMN IF NOT EXISTS demo_seed_key varchar(80);
CREATE UNIQUE INDEX IF NOT EXISTS idx_events_demo_seed_key ON events(demo_seed_key) WHERE demo_seed_key IS NOT NULL;
