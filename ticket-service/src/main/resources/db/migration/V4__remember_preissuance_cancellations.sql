CREATE TABLE ticket_cancellation_ledger (
  cancellation_key varchar(160) PRIMARY KEY,
  cancelled_at timestamptz NOT NULL
);
