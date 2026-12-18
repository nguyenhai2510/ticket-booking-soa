ALTER TABLE events ADD COLUMN IF NOT EXISTS event_end_at timestamp;
ALTER TABLE events ADD COLUMN IF NOT EXISTS cancelled_at timestamptz;

CREATE TABLE IF NOT EXISTS event_changes (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL REFERENCES events(id),
    actor_id uuid NOT NULL,
    kind varchar(20) NOT NULL,
    reason varchar(1000) NOT NULL,
    old_event_date timestamp,
    new_event_date timestamp,
    old_location varchar(255),
    new_location varchar(255),
    event_title varchar(255) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at timestamptz
);
ALTER TABLE event_changes ADD COLUMN IF NOT EXISTS old_event_end_at timestamp;
ALTER TABLE event_changes ADD COLUMN IF NOT EXISTS new_event_end_at timestamp;
ALTER TABLE event_changes ADD COLUMN IF NOT EXISTS old_map_url varchar(255);
ALTER TABLE event_changes ADD COLUMN IF NOT EXISTS new_map_url varchar(255);
CREATE INDEX IF NOT EXISTS idx_event_changes_pending ON event_changes(created_at) WHERE delivered_at IS NULL;
