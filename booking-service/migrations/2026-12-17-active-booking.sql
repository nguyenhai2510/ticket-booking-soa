-- Existing conflicting rows must be reconciled before this migration; it does not delete data.
-- PENDING and COMPENSATING can hold inventory even without a final reservation result.
CREATE UNIQUE INDEX IF NOT EXISTS uq_bookings_active_user_event
    ON bookings (user_id, event_id)
    WHERE status IN ('PENDING', 'RESERVED', 'COMPENSATING');
