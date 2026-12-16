INSERT INTO ticket_cancellation_ledger(cancellation_key,cancelled_at)
SELECT regexp_replace(dedupe_key, ':(refund-completed|cancelled|expired|failed):v[0-9]+$', ''),
       COALESCE(processed_at,updated_at)
FROM domain_event_consumer_inbox
WHERE consumer_name='ticket-service' AND status='PROCESSED'
  AND ((event_type='payment.refund.completed.v1' AND dedupe_key ~ '^payment:.+:refund-completed:v[0-9]+$')
    OR (event_type IN ('reservation.cancelled.v1','reservation.expired.v1','reservation.failed.v1')
      AND dedupe_key ~ '^reservation:[0-9]+:(cancelled|expired|failed):v[0-9]+$'))
ON CONFLICT DO NOTHING;
