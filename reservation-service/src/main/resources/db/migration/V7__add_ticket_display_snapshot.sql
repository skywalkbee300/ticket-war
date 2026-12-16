ALTER TABLE reservation_seat_identity
  ADD COLUMN away_team varchar(100),
  ADD COLUMN game_status varchar(30) NOT NULL DEFAULT 'SCHEDULED',
  ADD COLUMN game_status_reason varchar(500);
