ALTER TABLE tickets
  ADD COLUMN IF NOT EXISTS delivery_method VARCHAR(30);

UPDATE tickets
SET delivery_method = 'BOX_OFFICE_PAPER'
WHERE delivery_method IS NULL
  AND reservation_id IN (
    SELECT id
    FROM reservations
    WHERE booking_channel = 'BOX_OFFICE'
  );

UPDATE tickets
SET delivery_method = 'MOBILE_QR'
WHERE delivery_method IS NULL;

ALTER TABLE tickets
  ALTER COLUMN delivery_method SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_tickets_delivery_method ON tickets(delivery_method);
