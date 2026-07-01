CREATE TABLE game_settlements (
  id BIGSERIAL PRIMARY KEY,
  game_id BIGINT NOT NULL UNIQUE REFERENCES games(id),
  status VARCHAR(30) NOT NULL,
  validation_status VARCHAR(30) NOT NULL,
  blocking_issue_count INTEGER NOT NULL DEFAULT 0,
  warning_issue_count INTEGER NOT NULL DEFAULT 0,
  validation_message VARCHAR(500),
  closed_by BIGINT,
  closed_at TIMESTAMPTZ,
  reopened_by BIGINT,
  reopened_at TIMESTAMPTZ,
  reason VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_game_settlements_status ON game_settlements(status);
CREATE INDEX idx_game_settlements_validation_status ON game_settlements(validation_status);
