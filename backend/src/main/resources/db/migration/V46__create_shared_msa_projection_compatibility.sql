CREATE TABLE IF NOT EXISTS notification_user_contacts (
  id BIGINT PRIMARY KEY,
  email VARCHAR(120) NOT NULL,
  phone_number VARCHAR(30) NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO notification_user_contacts (id, email, phone_number, updated_at)
SELECT id, email, phone_number, updated_at
FROM users
ON CONFLICT (id) DO UPDATE SET
  email = EXCLUDED.email,
  phone_number = EXCLUDED.phone_number,
  updated_at = EXCLUDED.updated_at;

CREATE OR REPLACE FUNCTION sync_notification_user_contact()
RETURNS TRIGGER AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    DELETE FROM notification_user_contacts WHERE id = OLD.id;
    RETURN OLD;
  END IF;
  INSERT INTO notification_user_contacts (id, email, phone_number, updated_at)
  VALUES (NEW.id, NEW.email, NEW.phone_number, NEW.updated_at)
  ON CONFLICT (id) DO UPDATE SET
    email = EXCLUDED.email,
    phone_number = EXCLUDED.phone_number,
    updated_at = EXCLUDED.updated_at;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_notification_user_contact ON users;
CREATE TRIGGER trg_sync_notification_user_contact
AFTER INSERT OR UPDATE OF email, phone_number, updated_at OR DELETE ON users
FOR EACH ROW EXECUTE FUNCTION sync_notification_user_contact();

CREATE TABLE IF NOT EXISTS reservation_seat_inventory (
  seat_id BIGINT PRIMARY KEY,
  status VARCHAR(30) NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO reservation_seat_inventory (seat_id, status, updated_at)
SELECT id, status, updated_at
FROM seats
ON CONFLICT (seat_id) DO UPDATE SET
  status = EXCLUDED.status,
  updated_at = EXCLUDED.updated_at;

CREATE OR REPLACE FUNCTION sync_reservation_seat_inventory()
RETURNS TRIGGER AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    DELETE FROM reservation_seat_inventory WHERE seat_id = OLD.id;
    RETURN OLD;
  END IF;
  INSERT INTO reservation_seat_inventory (seat_id, status, updated_at)
  VALUES (NEW.id, NEW.status, NEW.updated_at)
  ON CONFLICT (seat_id) DO UPDATE SET
    status = EXCLUDED.status,
    updated_at = EXCLUDED.updated_at;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_reservation_seat_inventory ON seats;
CREATE TRIGGER trg_sync_reservation_seat_inventory
AFTER INSERT OR UPDATE OF status, updated_at OR DELETE ON seats
FOR EACH ROW EXECUTE FUNCTION sync_reservation_seat_inventory();

CREATE TABLE IF NOT EXISTS reporting_games (
  game_id BIGINT PRIMARY KEY,
  home_team VARCHAR(120) NOT NULL,
  away_team VARCHAR(120) NOT NULL,
  stadium_name VARCHAR(160) NOT NULL,
  starts_at TIMESTAMPTZ NOT NULL,
  status VARCHAR(30) NOT NULL,
  open_minutes_before_game BIGINT NULL,
  close_minutes_before_game BIGINT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS reporting_seats (
  seat_id BIGINT PRIMARY KEY,
  game_id BIGINT NOT NULL,
  seat_grade VARCHAR(30) NOT NULL,
  status VARCHAR(30) NOT NULL,
  metadata_updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reporting_seats_game_id ON reporting_seats(game_id);

CREATE TABLE IF NOT EXISTS reporting_payments (
  payment_request_id VARCHAR(120) PRIMARY KEY,
  provider_transaction_id VARCHAR(120) NULL,
  status VARCHAR(30) NOT NULL,
  amount INTEGER NOT NULL,
  payment_method_type VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
  booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  seat_grade VARCHAR(30) NOT NULL DEFAULT 'B',
  occurred_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reporting_payments_game_status
  ON reporting_payments(game_id, status);

CREATE TABLE IF NOT EXISTS reporting_tickets (
  ticket_number VARCHAR(120) PRIMARY KEY,
  status VARCHAR(30) NOT NULL,
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  owner_user_id BIGINT NULL,
  delivery_method VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
  updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_reporting_tickets_game_status
  ON reporting_tickets(game_id, status);

CREATE TABLE IF NOT EXISTS reporting_operational_failures (
  source VARCHAR(80) PRIMARY KEY,
  failure_count BIGINT NOT NULL DEFAULT 0,
  pending_count BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO reporting_games (
  game_id, home_team, away_team, stadium_name, starts_at, status,
  open_minutes_before_game, close_minutes_before_game, updated_at
)
SELECT g.id, g.home_team, g.away_team, g.stadium_name, g.starts_at, g.status,
  p.open_minutes_before_game, p.close_minutes_before_game, g.updated_at
FROM games g
LEFT JOIN stadium_reservation_policies p ON p.stadium_name = g.stadium_name
ON CONFLICT (game_id) DO UPDATE SET
  home_team = EXCLUDED.home_team,
  away_team = EXCLUDED.away_team,
  stadium_name = EXCLUDED.stadium_name,
  starts_at = EXCLUDED.starts_at,
  status = EXCLUDED.status,
  open_minutes_before_game = EXCLUDED.open_minutes_before_game,
  close_minutes_before_game = EXCLUDED.close_minutes_before_game,
  updated_at = EXCLUDED.updated_at;

INSERT INTO reporting_seats (
  seat_id, game_id, seat_grade, status, metadata_updated_at, updated_at
)
SELECT id, game_id, grade, status, updated_at, updated_at
FROM seats
ON CONFLICT (seat_id) DO UPDATE SET
  game_id = EXCLUDED.game_id,
  seat_grade = EXCLUDED.seat_grade,
  status = EXCLUDED.status,
  metadata_updated_at = EXCLUDED.metadata_updated_at,
  updated_at = EXCLUDED.updated_at;

INSERT INTO reporting_payments (
  payment_request_id, provider_transaction_id, status, amount, payment_method_type,
  booking_channel, game_id, seat_id, seat_grade, occurred_at, updated_at
)
SELECT p.payment_request_id, p.provider_transaction_id, p.status, p.amount,
  COALESCE(p.payment_method_type, 'UNKNOWN'),
  COALESCE(p.booking_channel, r.booking_channel, 'ONLINE'),
  r.game_id, r.seat_id, s.grade,
  COALESCE(p.responded_at, p.requested_at, p.created_at), p.updated_at
FROM payments p
JOIN reservations r ON r.id = p.reservation_id
JOIN seats s ON s.id = r.seat_id
ON CONFLICT (payment_request_id) DO UPDATE SET
  provider_transaction_id = EXCLUDED.provider_transaction_id,
  status = EXCLUDED.status,
  amount = EXCLUDED.amount,
  payment_method_type = EXCLUDED.payment_method_type,
  booking_channel = EXCLUDED.booking_channel,
  game_id = EXCLUDED.game_id,
  seat_id = EXCLUDED.seat_id,
  seat_grade = EXCLUDED.seat_grade,
  occurred_at = EXCLUDED.occurred_at,
  updated_at = EXCLUDED.updated_at;

INSERT INTO reporting_tickets (
  ticket_number, status, game_id, seat_id, owner_user_id, delivery_method, updated_at
)
SELECT ticket_number, status, game_id, seat_id, COALESCE(owner_user_id, user_id),
  delivery_method, updated_at
FROM tickets
ON CONFLICT (ticket_number) DO UPDATE SET
  status = EXCLUDED.status,
  game_id = EXCLUDED.game_id,
  seat_id = EXCLUDED.seat_id,
  owner_user_id = EXCLUDED.owner_user_id,
  delivery_method = EXCLUDED.delivery_method,
  updated_at = EXCLUDED.updated_at;

CREATE OR REPLACE FUNCTION sync_reporting_game_projection()
RETURNS TRIGGER AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    DELETE FROM reporting_games WHERE game_id = OLD.id;
    RETURN OLD;
  END IF;
  INSERT INTO reporting_games (
    game_id, home_team, away_team, stadium_name, starts_at, status,
    open_minutes_before_game, close_minutes_before_game, updated_at
  )
  VALUES (
    NEW.id, NEW.home_team, NEW.away_team, NEW.stadium_name, NEW.starts_at, NEW.status,
    (SELECT open_minutes_before_game FROM stadium_reservation_policies
      WHERE stadium_name = NEW.stadium_name LIMIT 1),
    (SELECT close_minutes_before_game FROM stadium_reservation_policies
      WHERE stadium_name = NEW.stadium_name LIMIT 1),
    NEW.updated_at
  )
  ON CONFLICT (game_id) DO UPDATE SET
    home_team = EXCLUDED.home_team,
    away_team = EXCLUDED.away_team,
    stadium_name = EXCLUDED.stadium_name,
    starts_at = EXCLUDED.starts_at,
    status = EXCLUDED.status,
    open_minutes_before_game = EXCLUDED.open_minutes_before_game,
    close_minutes_before_game = EXCLUDED.close_minutes_before_game,
    updated_at = EXCLUDED.updated_at;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_reporting_game_projection ON games;
CREATE TRIGGER trg_sync_reporting_game_projection
AFTER INSERT OR UPDATE OR DELETE ON games
FOR EACH ROW EXECUTE FUNCTION sync_reporting_game_projection();

CREATE OR REPLACE FUNCTION sync_reporting_stadium_policy_projection()
RETURNS TRIGGER AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    UPDATE reporting_games
    SET open_minutes_before_game = NULL,
        close_minutes_before_game = NULL,
        updated_at = NOW()
    WHERE stadium_name = OLD.stadium_name;
    RETURN OLD;
  END IF;
  UPDATE reporting_games
  SET open_minutes_before_game = NEW.open_minutes_before_game,
      close_minutes_before_game = NEW.close_minutes_before_game,
      updated_at = NOW()
  WHERE stadium_name = NEW.stadium_name;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_reporting_stadium_policy_projection
  ON stadium_reservation_policies;
CREATE TRIGGER trg_sync_reporting_stadium_policy_projection
AFTER INSERT OR UPDATE OR DELETE ON stadium_reservation_policies
FOR EACH ROW EXECUTE FUNCTION sync_reporting_stadium_policy_projection();

CREATE OR REPLACE FUNCTION sync_reporting_seat_projection()
RETURNS TRIGGER AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    DELETE FROM reporting_seats WHERE seat_id = OLD.id;
    RETURN OLD;
  END IF;
  INSERT INTO reporting_seats (
    seat_id, game_id, seat_grade, status, metadata_updated_at, updated_at
  )
  VALUES (NEW.id, NEW.game_id, NEW.grade, NEW.status, NEW.updated_at, NEW.updated_at)
  ON CONFLICT (seat_id) DO UPDATE SET
    game_id = EXCLUDED.game_id,
    seat_grade = EXCLUDED.seat_grade,
    status = EXCLUDED.status,
    metadata_updated_at = EXCLUDED.metadata_updated_at,
    updated_at = EXCLUDED.updated_at;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_reporting_seat_projection ON seats;
CREATE TRIGGER trg_sync_reporting_seat_projection
AFTER INSERT OR UPDATE OR DELETE ON seats
FOR EACH ROW EXECUTE FUNCTION sync_reporting_seat_projection();

CREATE OR REPLACE FUNCTION sync_reporting_payment_projection()
RETURNS TRIGGER AS $$
DECLARE
  source_reservation reservations%ROWTYPE;
  source_seat seats%ROWTYPE;
BEGIN
  IF TG_OP = 'DELETE' THEN
    DELETE FROM reporting_payments WHERE payment_request_id = OLD.payment_request_id;
    RETURN OLD;
  END IF;

  SELECT * INTO source_reservation FROM reservations WHERE id = NEW.reservation_id;
  SELECT * INTO source_seat FROM seats WHERE id = source_reservation.seat_id;
  IF source_reservation.id IS NULL OR source_seat.id IS NULL THEN
    RETURN NEW;
  END IF;

  INSERT INTO reporting_payments (
    payment_request_id, provider_transaction_id, status, amount, payment_method_type,
    booking_channel, game_id, seat_id, seat_grade, occurred_at, updated_at
  )
  VALUES (
    NEW.payment_request_id, NEW.provider_transaction_id, NEW.status, NEW.amount,
    COALESCE(NEW.payment_method_type, 'UNKNOWN'),
    COALESCE(NEW.booking_channel, source_reservation.booking_channel, 'ONLINE'),
    source_reservation.game_id, source_reservation.seat_id, source_seat.grade,
    COALESCE(NEW.responded_at, NEW.requested_at, NEW.created_at), NEW.updated_at
  )
  ON CONFLICT (payment_request_id) DO UPDATE SET
    provider_transaction_id = EXCLUDED.provider_transaction_id,
    status = EXCLUDED.status,
    amount = EXCLUDED.amount,
    payment_method_type = EXCLUDED.payment_method_type,
    booking_channel = EXCLUDED.booking_channel,
    game_id = EXCLUDED.game_id,
    seat_id = EXCLUDED.seat_id,
    seat_grade = EXCLUDED.seat_grade,
    occurred_at = EXCLUDED.occurred_at,
    updated_at = EXCLUDED.updated_at;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_reporting_payment_projection ON payments;
CREATE TRIGGER trg_sync_reporting_payment_projection
AFTER INSERT OR UPDATE OR DELETE ON payments
FOR EACH ROW EXECUTE FUNCTION sync_reporting_payment_projection();

CREATE OR REPLACE FUNCTION sync_reporting_ticket_projection()
RETURNS TRIGGER AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    DELETE FROM reporting_tickets WHERE ticket_number = OLD.ticket_number;
    RETURN OLD;
  END IF;
  INSERT INTO reporting_tickets (
    ticket_number, status, game_id, seat_id, owner_user_id, delivery_method, updated_at
  )
  VALUES (
    NEW.ticket_number, NEW.status, NEW.game_id, NEW.seat_id,
    COALESCE(NEW.owner_user_id, NEW.user_id), NEW.delivery_method, NEW.updated_at
  )
  ON CONFLICT (ticket_number) DO UPDATE SET
    status = EXCLUDED.status,
    game_id = EXCLUDED.game_id,
    seat_id = EXCLUDED.seat_id,
    owner_user_id = EXCLUDED.owner_user_id,
    delivery_method = EXCLUDED.delivery_method,
    updated_at = EXCLUDED.updated_at;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_reporting_ticket_projection ON tickets;
CREATE TRIGGER trg_sync_reporting_ticket_projection
AFTER INSERT OR UPDATE OR DELETE ON tickets
FOR EACH ROW EXECUTE FUNCTION sync_reporting_ticket_projection();

CREATE OR REPLACE FUNCTION refresh_reporting_notification_failures()
RETURNS TRIGGER AS $$
BEGIN
  INSERT INTO reporting_operational_failures (source, failure_count, pending_count, updated_at)
  VALUES (
    'notification',
    (SELECT COUNT(*) FROM user_notifications
      WHERE email_status IN ('FAILED', 'PERMANENTLY_FAILED')
         OR sms_status IN ('FAILED', 'PERMANENTLY_FAILED')),
    0,
    NOW()
  )
  ON CONFLICT (source) DO UPDATE SET
    failure_count = EXCLUDED.failure_count,
    pending_count = EXCLUDED.pending_count,
    updated_at = EXCLUDED.updated_at;
  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_refresh_reporting_notification_failures ON user_notifications;
CREATE TRIGGER trg_refresh_reporting_notification_failures
AFTER INSERT OR UPDATE OF email_status, sms_status OR DELETE ON user_notifications
FOR EACH STATEMENT EXECUTE FUNCTION refresh_reporting_notification_failures();

CREATE OR REPLACE FUNCTION refresh_reporting_support_inquiries()
RETURNS TRIGGER AS $$
BEGIN
  INSERT INTO reporting_operational_failures (source, failure_count, pending_count, updated_at)
  VALUES (
    'support-inquiry',
    0,
    (SELECT COUNT(*) FROM support_inquiries WHERE status IN ('RECEIVED', 'IN_PROGRESS')),
    NOW()
  )
  ON CONFLICT (source) DO UPDATE SET
    failure_count = EXCLUDED.failure_count,
    pending_count = EXCLUDED.pending_count,
    updated_at = EXCLUDED.updated_at;
  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_refresh_reporting_support_inquiries ON support_inquiries;
CREATE TRIGGER trg_refresh_reporting_support_inquiries
AFTER INSERT OR UPDATE OF status OR DELETE ON support_inquiries
FOR EACH STATEMENT EXECUTE FUNCTION refresh_reporting_support_inquiries();

INSERT INTO reporting_operational_failures (source, failure_count, pending_count, updated_at)
VALUES
  ('notification', (SELECT COUNT(*) FROM user_notifications
    WHERE email_status IN ('FAILED', 'PERMANENTLY_FAILED')
       OR sms_status IN ('FAILED', 'PERMANENTLY_FAILED')), 0, NOW()),
  ('support-inquiry', 0, (SELECT COUNT(*) FROM support_inquiries
    WHERE status IN ('RECEIVED', 'IN_PROGRESS')), NOW())
ON CONFLICT (source) DO UPDATE SET
  failure_count = EXCLUDED.failure_count,
  pending_count = EXCLUDED.pending_count,
  updated_at = EXCLUDED.updated_at;
