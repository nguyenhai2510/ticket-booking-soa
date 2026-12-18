CREATE TABLE IF NOT EXISTS ticket_email_outbox (
    booking_id uuid PRIMARY KEY REFERENCES bookings(id) ON DELETE CASCADE,
    state varchar(16) NOT NULL DEFAULT 'PENDING' CHECK (state IN ('PENDING', 'SENT')),
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at timestamptz,
    requested_by uuid,
    requested_at timestamptz
);
CREATE INDEX IF NOT EXISTS idx_ticket_email_pending ON ticket_email_outbox(next_attempt_at) WHERE state = 'PENDING';
