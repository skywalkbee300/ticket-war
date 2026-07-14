# MSA Populated Cutover Rehearsal v1

## Purpose

This rehearsal verifies that non-empty payment, reservation, ticket, notification, and reporting data can move from the shared compatibility database to isolated service databases without loss or duplication.

The fixture is for disposable local data only. Never run it against a production database.

## Prerequisites

Start the shared stack and isolated service databases before running the rehearsal.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml -f docker-compose.msa-isolated.yml up -d --build
```

The isolated payment, reservation, and ticket databases must be a clean target or contain only
records previously copied from the shared source. The backfill validates all three targets before
writing to any service DB and intentionally refuses to delete target-only records, because deleting
them could discard valid service-owned data. If a disposable local rehearsal has stale target data,
recreate only the isolated DB volumes before rerunning it.

For disposable local data, use the guarded reset helper. It removes only the five isolated service
database volumes; it does not remove the shared PostgreSQL, Redis, Kafka, backend, frontend, or
gateway data.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa-db/reset-isolated-databases.ps1 -AllowDataDestruction
```

## Run

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa-db/rehearse-populated-cutover.ps1 -AllowDataMutation -SkipGatewaySmoke
```

Remove `-SkipGatewaySmoke` when the gateway cutover profile is running on `http://127.0.0.1:18080`.

The rehearsal performs these steps:

1. Create one deterministic connected reservation/payment/ticket fixture in the shared DB after explicit mutation approval.
2. Backfill every isolated service DB.
3. Repeat the same backfill to prove idempotency.
4. Require non-empty payment, reservation, and ticket data.
5. Compare row counts and deterministic digests.
6. Reject orphan payment/reservation/ticket/seat references.
7. Optionally run the gateway cutover smoke test.

## Expected Result

- `payments`, `reservations`, and `tickets` contain at least one row.
- Shared and isolated counts match.
- Shared and isolated digests match.
- Repeating the backfill does not increase logical row counts.
- No source relationship check reports an orphan.

## Rollback

The recommended rollback is to discard the isolated local Docker volumes and recreate the stack. The fixture
uses checked `msa-cutover-fixture` business keys and generated primary keys. Existing records are only
reused when every fixture ownership marker matches; otherwise the rehearsal fails without overwriting
the conflicting record.
