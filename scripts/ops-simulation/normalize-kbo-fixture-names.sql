-- Local-only display-name upgrade. Keep game/seat/reservation/payment/ticket IDs.
BEGIN;
DO $$
DECLARE
  target_table TEXT;
  changed INTEGER;
BEGIN
  FOREACH target_table IN ARRAY ARRAY['games', 'tickets', 'reporting_games'] LOOP
    IF EXISTS (
      SELECT 1 FROM information_schema.columns
      WHERE table_schema = 'public' AND table_name = target_table AND column_name = 'home_team'
    ) THEN
      EXECUTE format(
        'UPDATE public.%I SET home_team = $1, away_team = $2, stadium_name = $3
         WHERE home_team = $4 AND away_team = $5 AND stadium_name = $6', target_table
      ) USING 'LG 트윈스', '두산 베어스', '잠실 야구장',
              'Simulation Bears', 'Simulation Twins', 'Simulation Park';
      GET DIAGNOSTICS changed = ROW_COUNT;
      RAISE NOTICE '%: renamed % fixture rows', target_table, changed;
    END IF;
  END LOOP;
END $$;
COMMIT;
