CREATE TABLE reservation_season_seat_lock (id INTEGER PRIMARY KEY);
INSERT INTO reservation_season_seat_lock(id) VALUES (1);

CREATE TABLE reservation_seat_identity (
  seat_id BIGINT PRIMARY KEY,
  game_id BIGINT NOT NULL,
  home_team VARCHAR(100) NOT NULL,
  season_year INTEGER NOT NULL,
  starts_at TIMESTAMPTZ NOT NULL,
  stadium_name VARCHAR(120) NOT NULL,
  section VARCHAR(30) NOT NULL,
  row_label VARCHAR(20) NOT NULL,
  seat_number INTEGER NOT NULL,
  source_status VARCHAR(30) NOT NULL
);
CREATE INDEX idx_season_seat_identity ON reservation_seat_identity(home_team,season_year,stadium_name,section,row_label,seat_number);

CREATE TABLE reservation_season_seats (
  subscription_id BIGINT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  home_team VARCHAR(100) NOT NULL,
  season_year INTEGER NOT NULL,
  stadium_name VARCHAR(120) NOT NULL,
  section VARCHAR(30) NOT NULL,
  row_label VARCHAR(20) NOT NULL,
  seat_number INTEGER NOT NULL,
  created_at TIMESTAMPTZ NOT NULL,
  UNIQUE(home_team,season_year,stadium_name,section,row_label,seat_number),
  CHECK(seat_number > 0)
);
