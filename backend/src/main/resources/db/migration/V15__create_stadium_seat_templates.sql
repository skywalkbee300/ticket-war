CREATE TABLE IF NOT EXISTS stadium_seat_templates (
  id BIGSERIAL PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  stadium_name VARCHAR(120) NOT NULL,
  description VARCHAR(500),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  version BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT uq_stadium_seat_templates_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS stadium_seat_template_rules (
  id BIGSERIAL PRIMARY KEY,
  template_id BIGINT NOT NULL REFERENCES stadium_seat_templates(id) ON DELETE CASCADE,
  section VARCHAR(30) NOT NULL,
  row_start INT NOT NULL,
  row_end INT NOT NULL,
  seat_start INT NOT NULL,
  seat_end INT NOT NULL,
  grade VARCHAR(30) NOT NULL,
  price INT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  version BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT chk_stadium_seat_template_rule_rows CHECK (row_start > 0 AND row_end >= row_start),
  CONSTRAINT chk_stadium_seat_template_rule_seats CHECK (seat_start > 0 AND seat_end >= seat_start),
  CONSTRAINT chk_stadium_seat_template_rule_price CHECK (price > 0)
);

CREATE INDEX IF NOT EXISTS idx_stadium_seat_templates_stadium_name
  ON stadium_seat_templates (stadium_name);

CREATE INDEX IF NOT EXISTS idx_stadium_seat_template_rules_template
  ON stadium_seat_template_rules (template_id);
