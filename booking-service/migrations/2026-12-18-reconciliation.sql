CREATE TABLE IF NOT EXISTS reconciliation_actions (
    id bigserial PRIMARY KEY,
    provider_id bigint NOT NULL REFERENCES sepay_transactions(provider_id),
    admin_id uuid NOT NULL,
    action varchar(32) NOT NULL,
    reason varchar(1000) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS approval_admin_id uuid;
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS approval_reason varchar(1000);
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS recovery_attempted_at timestamptz;
CREATE INDEX IF NOT EXISTS ix_sepay_pending ON sepay_transactions(received_at) WHERE outcome IN ('PENDING', 'PENDING_ADMIN');
