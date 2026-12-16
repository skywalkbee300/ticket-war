# Browser Release E2E v1

The existing `src/e2e` suite is a fast mocked component flow. The Playwright suite in `frontend/e2e-browser` drives a real Chromium browser against a running gateway and backend.
Use the same `localhost` origin documented in `CORS_ALLOWED_ORIGINS`; mixing it with `127.0.0.1`
causes browsers to correctly reject credentialed cross-origin authentication.

## Prerequisites

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml -f docker-compose.msa-isolated.yml up -d --build
powershell -ExecutionPolicy Bypass -File scripts/ops-simulation/seed-local-simulation.ps1 -PreferDocker
cd frontend
npx playwright install chromium
```

## Stable release smoke

```powershell
npm run test:browser-e2e
```

This covers anonymous schedule access, user login/ticket history, administrator authorization, desktop Chromium, and a mobile Chromium viewport.

## Booking window smoke

```powershell
$env:PLAYWRIGHT_RUN_BOOKING = "true"
npm run test:browser-e2e
```

The booking smoke uses the dedicated `sim-browser@example.com` account and verifies section/seat
selection, atomic Hold, discount/delivery navigation, sandbox approval, booking completion, and the
issued-ticket page. It is separated from the default suite because it mutates booking data and queue
capacity/game opening policies are intentionally configurable.

## Actual Kafka / Isolated DB Regression

`e2e-browser/msa-runtime.spec.ts` uses real APIs, Kafka, Saga and isolated service databases.
It is not a mocked UI test. Enable it only on localhost with the dedicated simulation accounts and
a future game marked `Local operations validation scenario`.

Prerequisites:

- Gateway cutover and isolated DB profiles are running, with Kafka producers/consumers enabled.
- `NOTIFICATION_EMAIL_ENABLED=false` in backend and notification-service. No real email is sent.
- Temporarily enable `PAYMENT_PUBLIC_SANDBOX_ACTIONS_ENABLED=true` in the local payment-service.
  Restore its previous value and recreate payment-service after the test. Never enable this for a public deployment.
- Configure the same nonempty `USER_DIRECTORY_INTERNAL_API_TOKEN` in backend and ticket-service.
  Use a dedicated random value, not a PG key or a shared service token.
- Reservation migration V7 is applied; backend catalog sync supplies opponent/game display fields.

```powershell
$env:PLAYWRIGHT_RUN_MSA = 'true'
npm run test:browser-e2e -- --project=desktop-chromium --workers=1 --grep 'isolated MSA'
Remove-Item Env:PLAYWRIGHT_RUN_MSA
```

The test uses the local sandbox success action, not a Toss approval/charge. It checks coupon registration
errors, server-side discounts, payment-pending state, duplicate approval idempotency, Kafka issuance with
complete display snapshots, Saga completion, gift ownership before/after acceptance, prohibition of onward
transfer, return to the original owner, prohibition of a second transfer, cancellation and coupon restoration.
Cleanup cancels only its own payment, releases its hold/queue session and disables its own campaign.
Cancelled transactions remain as local test audit history. No general fixture reset or DB backfill is run.

Toss/hCaptcha are separate opt-in checks (`PLAYWRIGHT_RUN_TOSS=true`, `PLAYWRIGHT_RUN_CAPTCHA=true`).
The Toss test renders the real test widget but does not click its final payment button.

Existing historical tickets with missing snapshots are not automatically repaired by migration V7.
That requires a separately validated projection backfill; do not rerun the shared-DB migration over live
service-owned transactions just to repair old test data.
