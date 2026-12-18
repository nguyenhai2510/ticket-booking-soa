-- Existing cancelled bookings retain NULL: their cause cannot be inferred safely.
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS cancellation_reason varchar(32);
