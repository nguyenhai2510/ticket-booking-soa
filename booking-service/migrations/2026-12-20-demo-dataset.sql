-- Existing bookings are real; new bookings snapshot the Event dataset.
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS dataset varchar(20) NOT NULL DEFAULT 'REAL';
CREATE INDEX IF NOT EXISTS idx_bookings_dataset ON bookings(dataset);
