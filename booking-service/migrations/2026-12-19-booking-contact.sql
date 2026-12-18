-- Older bookings remain unchanged; their contact data cannot be reconstructed safely.
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS contact_name varchar(120);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS contact_email varchar(254);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS contact_phone varchar(25);
