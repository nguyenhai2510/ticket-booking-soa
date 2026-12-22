-- Only for a completely empty Booking database. Existing data must use upgrade mode.
CREATE TABLE bookings (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    event_id uuid NOT NULL,
    booking_time timestamptz NOT NULL,
    reserved_until timestamptz,
    status varchar(50) NOT NULL CHECK (status IN ('PENDING','RESERVED','CONFIRMED','FAILED','CANCELLED','COMPENSATING')),
    total_amount numeric(12,2) NOT NULL
);
CREATE TABLE booking_items (
    id uuid PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES bookings(id),
    ticket_category_id uuid NOT NULL,
    quantity integer NOT NULL,
    price numeric(12,2) NOT NULL
);
