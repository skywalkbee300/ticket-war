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
