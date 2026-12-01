-- Price shown to the customer when they booked, looked up from the repair price list.
ALTER TABLE appointment ADD COLUMN IF NOT EXISTS estimated_price NUMERIC(10,2);
