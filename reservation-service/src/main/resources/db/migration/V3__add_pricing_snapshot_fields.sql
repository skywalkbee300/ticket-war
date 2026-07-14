ALTER TABLE reservations
  ADD COLUMN IF NOT EXISTS base_price_snapshot INTEGER NULL,
  ADD COLUMN IF NOT EXISTS discount_amount_snapshot INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS pricing_policy_name VARCHAR(120) NULL,
  ADD COLUMN IF NOT EXISTS promotion_code VARCHAR(60) NULL,
  ADD COLUMN IF NOT EXISTS promotion_discount_amount_snapshot INTEGER NOT NULL DEFAULT 0;

UPDATE reservations
SET base_price_snapshot = COALESCE(base_price_snapshot, price_snapshot),
    discount_amount_snapshot = COALESCE(discount_amount_snapshot, 0),
    promotion_discount_amount_snapshot = COALESCE(promotion_discount_amount_snapshot, 0)
WHERE base_price_snapshot IS NULL
   OR discount_amount_snapshot IS NULL
   OR promotion_discount_amount_snapshot IS NULL;

CREATE INDEX IF NOT EXISTS idx_reservations_user_promotion_status
  ON reservations(user_id, promotion_code, status);
