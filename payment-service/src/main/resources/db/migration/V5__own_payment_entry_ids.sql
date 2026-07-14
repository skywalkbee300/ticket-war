CREATE SEQUENCE IF NOT EXISTS payments_id_seq;

SELECT setval(
  'payments_id_seq',
  COALESCE((SELECT MAX(id) FROM payments), 0) + 1,
  FALSE
);

ALTER SEQUENCE payments_id_seq OWNED BY payments.id;
ALTER TABLE payments ALTER COLUMN id SET DEFAULT nextval('payments_id_seq');
