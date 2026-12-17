param(
  [string]$Container = 'ticket-war-payment-db',
  [string]$Database = 'ticket_payment',
  [string]$Username = 'ticket_payment_user'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$source = Get-Content -Raw (Join-Path $root 'payment-service/src/main/java/com/ticketwar/paymentservice/saga/JdbcPaymentSagaStore.java')
function Get-Sql([string]$Method, [hashtable]$Values) {
  $match = [regex]::Match($source, '(?s)(?:public|private) (?:boolean|void) ' + $Method + '\(.*?"""(.*?)"""')
  if (-not $match.Success) { throw "SQL not found for $Method" }
  $sql = $match.Groups[1].Value
  foreach ($key in $Values.Keys) { $sql = [regex]::Replace($sql, '(?<!:):' + $key + '\b', [string]$Values[$key]) }
  return $sql + ';'
}
$values = @{
  eventId="'local-recovery-check'";eventType="'ticket.issued.v1'";payload="'{}'";
  now="'2026-12-01T00:00:00Z'::timestamptz";staleBefore="'2026-11-30T23:55:00Z'::timestamptz";lease="'lease-a'"
}
$claimA = Get-Sql 'claimEvent' $values
$values.lease="'lease-b'"
$claimB = Get-Sql 'claimEvent' $values
$values.paymentRequestId="'pay-test'";$values.status="'PROCESSED'";$values.error='NULL'
$values.lease="'lease-a'";$finishA=Get-Sql 'updateEvent' $values
$values.lease="'lease-b'";$finishB=Get-Sql 'updateEvent' $values
$sql = @'
BEGIN;
CREATE TEMP TABLE payment_saga_events (LIKE public.payment_saga_events INCLUDING ALL);
'@ + "`n" + $claimA + "`n" + $claimB + @'

DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM payment_saga_events WHERE lease_token='lease-a') THEN RAISE EXCEPTION 'Active lease was stolen'; END IF;
END $$;
UPDATE payment_saga_events SET updated_at='2026-11-30T23:54:00Z';
'@ + "`n" + $claimB + "`n" + $finishA + @'

DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM payment_saga_events WHERE lease_token='lease-b' AND status='PROCESSING') THEN RAISE EXCEPTION 'Stale worker overwrote the new lease'; END IF;
END $$;
'@ + "`n" + $finishB + @'

DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM payment_saga_events WHERE lease_token='lease-b' AND status='PROCESSED') THEN RAISE EXCEPTION 'Recovered event did not complete'; END IF;
END $$;
ROLLBACK;
'@
$sql | & docker exec -i $Container psql -q -v ON_ERROR_STOP=1 -U $Username -d $Database
if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL Saga lease recovery verification failed.' }
Write-Host 'PASS actual repository SQL: active lease protection, abandoned lease recovery, stale-worker fencing. Temporary tables rolled back.'
