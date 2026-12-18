CREATE TABLE IF NOT EXISTS booking_admin_actions (
    id bigserial PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES bookings(id),
    admin_id uuid NOT NULL,
    action varchar(32) NOT NULL,
    reason varchar(1000) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_booking_admin_actions_booking ON booking_admin_actions(booking_id, id);
