CREATE UNIQUE INDEX IF NOT EXISTS uq_reservations_active_or_confirmed_per_seat
    ON reservations (seat_id)
    WHERE status IN ('HOLDING', 'PAYMENT_PENDING', 'CONFIRMED');
