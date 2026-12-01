-- Several customers may book the same time: staff handle them in parallel.
-- The old index allowed only one active booking per date and time.
DROP INDEX IF EXISTS ux_appointment_slot;

-- What stays forbidden is the same phone number holding the same time twice (for example a double click).
-- Cancelled and no-show bookings are ignored. The old index made every active slot unique, so no
-- existing rows can break this one.
CREATE UNIQUE INDEX IF NOT EXISTS ux_appointment_phone_slot
    ON appointment (phone_key, appointment_date, slot_time) WHERE status = 'BOOKED';
