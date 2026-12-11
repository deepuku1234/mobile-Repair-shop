-- The exact spot for a pickup, taken from the customer's phone ("Use my current location").
-- Optional: a pickup can still be booked with only the typed address. Never set for shop visits.
-- Latitude fits NUMERIC(8,6) (up to 90.000000), longitude NUMERIC(9,6) (up to 180.000000): about 0.1 m.
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS pickup_lat NUMERIC(8,6);
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS pickup_lng NUMERIC(9,6);
-- How close the phone said the position was, in metres (a phone with GPS: tens of metres).
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS pickup_accuracy_m INTEGER;

-- A pin always has both coordinates, real ones, and belongs to a pickup.
ALTER TABLE appointment DROP CONSTRAINT IF EXISTS ck_appointment_pin_pair;
ALTER TABLE appointment ADD CONSTRAINT ck_appointment_pin_pair
    CHECK ((pickup_lat IS NULL) = (pickup_lng IS NULL));
ALTER TABLE appointment DROP CONSTRAINT IF EXISTS ck_appointment_pin_range;
ALTER TABLE appointment ADD CONSTRAINT ck_appointment_pin_range
    CHECK (pickup_lat BETWEEN -90 AND 90 AND pickup_lng BETWEEN -180 AND 180
           AND (pickup_accuracy_m IS NULL OR pickup_accuracy_m >= 0));
ALTER TABLE appointment DROP CONSTRAINT IF EXISTS ck_appointment_pin_pickup_only;
ALTER TABLE appointment ADD CONSTRAINT ck_appointment_pin_pickup_only
    CHECK (pickup_lat IS NULL OR service_type = 'PICKUP');
