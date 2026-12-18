CREATE TABLE IF NOT EXISTS event_change_receipts (
    change_id uuid PRIMARY KEY,
    event_id uuid NOT NULL,
    received_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS event_change_email_outbox (
    change_id uuid NOT NULL REFERENCES event_change_receipts(change_id),
    booking_id uuid NOT NULL REFERENCES bookings(id),
    recipient varchar(254) NOT NULL,
    subject text NOT NULL,
    body text NOT NULL,
    state varchar(12) NOT NULL DEFAULT 'PENDING',
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at timestamptz,
    PRIMARY KEY(change_id, booking_id)
);
CREATE INDEX IF NOT EXISTS idx_event_change_mail_pending ON event_change_email_outbox(next_attempt_at) WHERE state = 'PENDING';
