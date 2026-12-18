-- Speeds up buyer status polling without copying data between services.
CREATE INDEX IF NOT EXISTS ix_sepay_booking_outcome
    ON sepay_transactions (booking_id, transfer_type, outcome);
CREATE INDEX IF NOT EXISTS ix_bookings_user_time
    ON bookings (user_id, booking_time DESC);
