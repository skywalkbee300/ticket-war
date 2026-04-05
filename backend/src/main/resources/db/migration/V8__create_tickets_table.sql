CREATE TABLE IF NOT EXISTS tickets (
  id BIGSERIAL PRIMARY KEY,
  reservation_id BIGINT NOT NULL REFERENCES reservations(id) ON DELETE CASCADE,
  payment_id BIGINT NOT NULL REFERENCES payments(id) ON DELETE CASCADE,
  ticket_number VARCHAR(80) NOT NULL,
  qr_nonce VARCHAR(120) NOT NULL,
  status VARCHAR(20) NOT NULL,
  issued_at TIMESTAMPTZ NOT NULL,
  checked_in_at TIMESTAMPTZ NULL,
  checked_in_gate VARCHAR(80) NULL,
  checked_in_by_admin_id BIGINT NULL,
  cancelled_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (reservation_id),
  UNIQUE (payment_id),
  UNIQUE (ticket_number)
);

CREATE INDEX IF NOT EXISTS idx_tickets_ticket_number ON tickets(ticket_number);
CREATE INDEX IF NOT EXISTS idx_tickets_status ON tickets(status);
