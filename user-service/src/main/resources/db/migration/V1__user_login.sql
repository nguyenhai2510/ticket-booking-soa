CREATE TABLE IF NOT EXISTS users (
    id uuid PRIMARY KEY,
    created_at timestamp(6),
    username varchar(255) NOT NULL UNIQUE,
    password varchar(255) NOT NULL,
    email varchar(255) NOT NULL UNIQUE,
    role varchar(255) NOT NULL
);

-- Refuse ambiguous legacy accounts instead of merging identities.
CREATE UNIQUE INDEX IF NOT EXISTS users_email_lower_unique ON users (lower(email));
