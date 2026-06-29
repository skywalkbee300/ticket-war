ALTER TABLE reservations
  ADD COLUMN IF NOT EXISTS booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  ADD COLUMN IF NOT EXISTS booking_audience_type VARCHAR(30) NOT NULL DEFAULT 'GENERAL',
  ADD COLUMN IF NOT EXISTS price_snapshot INT NULL;

UPDATE reservations r
SET price_snapshot = s.price
FROM seats s
WHERE r.seat_id = s.id
  AND r.price_snapshot IS NULL;

ALTER TABLE payments
  ADD COLUMN IF NOT EXISTS booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  ADD COLUMN IF NOT EXISTS booking_audience_type VARCHAR(30) NOT NULL DEFAULT 'GENERAL';

UPDATE payments p
SET booking_channel = r.booking_channel,
    booking_audience_type = r.booking_audience_type
FROM reservations r
WHERE p.reservation_id = r.id
  AND (p.booking_channel IS NULL OR p.booking_channel = 'ONLINE');

ALTER TABLE tickets
  ADD COLUMN IF NOT EXISTS booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  ADD COLUMN IF NOT EXISTS booking_audience_type VARCHAR(30) NOT NULL DEFAULT 'GENERAL';

UPDATE tickets t
SET booking_channel = r.booking_channel,
    booking_audience_type = r.booking_audience_type
FROM reservations r
WHERE t.reservation_id = r.id
  AND (t.booking_channel IS NULL OR t.booking_channel = 'ONLINE');

ALTER TABLE admin_audit_logs
  ADD COLUMN IF NOT EXISTS channel VARCHAR(30) NULL,
  ADD COLUMN IF NOT EXISTS scope_type VARCHAR(40) NULL,
  ADD COLUMN IF NOT EXISTS scope_id VARCHAR(120) NULL;

CREATE INDEX IF NOT EXISTS idx_reservations_booking_channel
  ON reservations(booking_channel);

CREATE INDEX IF NOT EXISTS idx_reservations_booking_audience_type
  ON reservations(booking_audience_type);

CREATE INDEX IF NOT EXISTS idx_payments_booking_channel
  ON payments(booking_channel);

CREATE INDEX IF NOT EXISTS idx_payments_booking_audience_type
  ON payments(booking_audience_type);

CREATE INDEX IF NOT EXISTS idx_tickets_booking_channel
  ON tickets(booking_channel);

CREATE INDEX IF NOT EXISTS idx_tickets_booking_audience_type
  ON tickets(booking_audience_type);

CREATE INDEX IF NOT EXISTS idx_admin_audit_logs_channel_scope
  ON admin_audit_logs(channel, scope_type, scope_id);
