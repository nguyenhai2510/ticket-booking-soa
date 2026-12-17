ALTER TABLE users ADD COLUMN IF NOT EXISTS locked boolean NOT NULL DEFAULT false;
CREATE TABLE IF NOT EXISTS access_audit (
 id bigserial PRIMARY KEY,
 actor uuid NOT NULL,
 target uuid NOT NULL,
 previous_role varchar(255),
 new_role varchar(255) NOT NULL,
 previous_locked boolean,
 new_locked boolean NOT NULL,
 changed_at timestamptz NOT NULL DEFAULT current_timestamp
);
CREATE INDEX IF NOT EXISTS access_target ON access_audit(target,id);
