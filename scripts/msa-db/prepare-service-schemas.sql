-- Local helper for schema-separated MSA rehearsals.
-- This script intentionally keeps the existing shared DB and creates service schemas only.
-- Run manually after the base schema is ready:
--   psql "$DATABASE_URL" -f scripts/msa-db/prepare-service-schemas.sql

CREATE SCHEMA IF NOT EXISTS event_relay_schema;
CREATE SCHEMA IF NOT EXISTS notification_schema;
CREATE SCHEMA IF NOT EXISTS reporting_schema;
CREATE SCHEMA IF NOT EXISTS payment_schema;
CREATE SCHEMA IF NOT EXISTS reservation_schema;
CREATE SCHEMA IF NOT EXISTS ticket_schema;

-- Local shared user grants. Production-like rehearsals should replace this with
-- service-specific users such as ticket_payment_user and ticket_reservation_user.
GRANT USAGE, CREATE ON SCHEMA event_relay_schema TO ticket_user;
GRANT USAGE, CREATE ON SCHEMA notification_schema TO ticket_user;
GRANT USAGE, CREATE ON SCHEMA reporting_schema TO ticket_user;
GRANT USAGE, CREATE ON SCHEMA payment_schema TO ticket_user;
GRANT USAGE, CREATE ON SCHEMA reservation_schema TO ticket_user;
GRANT USAGE, CREATE ON SCHEMA ticket_schema TO ticket_user;

COMMENT ON SCHEMA event_relay_schema IS 'MSA transition schema for outbox/inbox relay tables.';
COMMENT ON SCHEMA notification_schema IS 'MSA transition schema owned by notification-service.';
COMMENT ON SCHEMA reporting_schema IS 'MSA transition schema owned by reporting-service.';
COMMENT ON SCHEMA payment_schema IS 'MSA transition schema owned by payment-service.';
COMMENT ON SCHEMA reservation_schema IS 'MSA transition schema owned by reservation-service.';
COMMENT ON SCHEMA ticket_schema IS 'MSA transition schema owned by ticket-service.';
