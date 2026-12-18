ALTER TABLE events ADD COLUMN IF NOT EXISTS publication_status varchar(20);
UPDATE events SET publication_status = 'PUBLISHED' WHERE publication_status IS NULL;
ALTER TABLE events ALTER COLUMN publication_status SET DEFAULT 'DRAFT';
ALTER TABLE events ALTER COLUMN publication_status SET NOT NULL;
ALTER TABLE events ALTER COLUMN title DROP NOT NULL;
ALTER TABLE events ALTER COLUMN location DROP NOT NULL;
ALTER TABLE events ALTER COLUMN event_date DROP NOT NULL;
ALTER TABLE events ADD COLUMN IF NOT EXISTS category varchar(255);
ALTER TABLE events ADD COLUMN IF NOT EXISTS map_url varchar(255);
ALTER TABLE events ADD COLUMN IF NOT EXISTS contact_info varchar(255);
ALTER TABLE events ADD COLUMN IF NOT EXISTS terms text;
ALTER TABLE events ADD COLUMN IF NOT EXISTS featured boolean NOT NULL DEFAULT false;
ALTER TABLE events ADD COLUMN IF NOT EXISTS draft_revision integer NOT NULL DEFAULT 0;
ALTER TABLE ticket_categories ADD COLUMN IF NOT EXISTS benefits text;
CREATE TABLE IF NOT EXISTS event_images (
    id uuid PRIMARY KEY,
    data bytea NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);
