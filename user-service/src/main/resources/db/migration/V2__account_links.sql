ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verified boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS session_version integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS verification_hash varchar(64),
    ADD COLUMN IF NOT EXISTS verification_until timestamptz,
    ADD COLUMN IF NOT EXISTS reset_hash varchar(64),
    ADD COLUMN IF NOT EXISTS reset_until timestamptz;
CREATE UNIQUE INDEX IF NOT EXISTS users_verification_hash ON users (verification_hash);
CREATE UNIQUE INDEX IF NOT EXISTS users_reset_hash ON users (reset_hash);
