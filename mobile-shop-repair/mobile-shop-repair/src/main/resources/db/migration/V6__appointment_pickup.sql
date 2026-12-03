-- How the phone reaches the shop: the customer brings it in (VISIT) or the shop collects it from the
-- customer's address (PICKUP). Every booking made before this change was a shop visit.
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS service_type VARCHAR(10) NOT NULL DEFAULT 'VISIT';
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS pickup_address  VARCHAR(300);
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS pickup_landmark VARCHAR(100);
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS pickup_pincode  VARCHAR(6);

-- Only the two known types, and a pickup always has an address and pincode to go to.
ALTER TABLE appointment DROP CONSTRAINT IF EXISTS ck_appointment_service_type;
ALTER TABLE appointment ADD CONSTRAINT ck_appointment_service_type
    CHECK (service_type IN ('VISIT', 'PICKUP'));
ALTER TABLE appointment DROP CONSTRAINT IF EXISTS ck_appointment_pickup_address;
ALTER TABLE appointment ADD CONSTRAINT ck_appointment_pickup_address
    CHECK (service_type <> 'PICKUP' OR (pickup_address IS NOT NULL AND pickup_pincode IS NOT NULL));
