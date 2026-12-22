-- Only for a completely empty Event database. Existing data must use upgrade mode.
CREATE TABLE events (
    id uuid PRIMARY KEY,
    created_at timestamp,
    title varchar(255),
    description text,
    location varchar(255),
    event_date timestamp,
    image_url varchar(255),
    version integer NOT NULL DEFAULT 0
);
CREATE TABLE ticket_categories (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL REFERENCES events(id),
    name varchar(255) NOT NULL,
    price numeric(12,2) NOT NULL,
    total_quantity integer NOT NULL,
    available_quantity integer NOT NULL,
    version integer NOT NULL DEFAULT 0
);
