CREATE TABLE IF NOT EXISTS sepay_transactions (
    provider_id bigint PRIMARY KEY,
    booking_id uuid,
    transfer_amount numeric(18,2) NOT NULL,
    transfer_type varchar(16) NOT NULL,
    transaction_time timestamptz NOT NULL,
    outcome varchar(32) NOT NULL,
    reason varchar(64),
    received_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS gateway varchar(128);
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS account_number varchar(128);
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS content varchar(2048);
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS reference_code varchar(128);
ALTER TABLE sepay_transactions ADD COLUMN IF NOT EXISTS extracted_code varchar(128);
