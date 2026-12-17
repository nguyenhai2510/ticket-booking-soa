-- Existing outstanding reservations must be reconciled before enabling this migration.
CREATE TABLE IF NOT EXISTS inventory_reservations (
    booking_id uuid PRIMARY KEY,
    items_signature text NOT NULL,
    state varchar(16) NOT NULL CHECK (state IN ('RESERVED', 'RELEASED')),
    reserved_at timestamp with time zone NOT NULL
);
