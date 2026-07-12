# Browser Release E2E v1

The existing `src/e2e` suite is a fast mocked component flow. The Playwright suite in `frontend/e2e-browser` drives a real Chromium browser against a running gateway and backend.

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

The booking smoke requires the simulation seed and verifies that the sports schedule opens the protected seat selection window. It is separated from the default suite because queue capacity and game opening policies are intentionally configurable.
