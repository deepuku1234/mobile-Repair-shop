-- A pickup that carries the customer's exact location (a pin) no longer has to have a typed address
-- and pincode: the pickup person can navigate to the pin. Without a pin, both are still required.
ALTER TABLE appointment DROP CONSTRAINT IF EXISTS ck_appointment_pickup_address;
ALTER TABLE appointment ADD CONSTRAINT ck_appointment_pickup_address
    CHECK (service_type <> 'PICKUP'
           OR pickup_lat IS NOT NULL
           OR (pickup_address IS NOT NULL AND pickup_pincode IS NOT NULL));
