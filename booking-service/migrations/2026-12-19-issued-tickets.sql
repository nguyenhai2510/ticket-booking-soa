CREATE TABLE IF NOT EXISTS issued_tickets (
    id uuid PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    booking_item_id uuid NOT NULL REFERENCES booking_items(id) ON DELETE CASCADE,
    ticket_category_id uuid NOT NULL,
    ordinal integer NOT NULL CHECK (ordinal > 0),
    qr_secret varchar(64) NOT NULL UNIQUE,
    issued_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (booking_item_id, ordinal)
);
CREATE INDEX IF NOT EXISTS ix_issued_tickets_booking ON issued_tickets (booking_id);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS ticket_recovery_attempted_at timestamptz;
