# Batch hold measurement

## Reproduce

From the repository root, with Docker Desktop and Node.js 22+ available:

    npm ci --prefix loadtest
    node loadtest/measure-batch-hold.mjs

The default is 1,000 trials (two competing HTTP requests per trial).

## Random Crowd Scenario

For one burst of 1,000 distinct synthetic user IDs competing for the same 100
seats, with two distinct pseudorandom seats selected per request:

    $env:MEASUREMENT_SCENARIO = 'random-crowd'
    $env:MEASUREMENT_USERS = '1000'
    $env:MEASUREMENT_SEATS = '100'
    $env:MEASUREMENT_SEED = '20261209'
    node loadtest/measure-batch-hold.mjs

The seed makes the xorshift32 selections reproducible; this is not cryptographic
randomness. Each user submits once, with no retries. This is one shared game, not
1,000 independent two-user trials. At most 50 users can acquire pairs. Random
pair fragmentation can leave seats available, so exactly 50 successes is NOT
the success criterion. HTTP 409 conflicts are expected outcomes and are counted
separately from unexpected HTTP statuses and transport errors.

The native HTTP client allows up to 1,000 sockets, registers all requests in one
event-loop turn and records client dispatch/flush windows, outstanding request
peaks and per-request latencies. A client burst is not a guarantee that the server
starts 1,000 transactions at exactly the same instant. All identity headers are
synthetic trusted-gateway fixtures: real login, CAPTCHA, queue admission, gateway,
payment, Kafka and multiple load-generator hosts are outside this test.

After all responses, the harness checks every successful pair against DB holds,
catalog, inventory and Redis ownership. Failed requests must own no DB holds or
Redis leases, and no seat can belong to two successful requests. Transport errors
or unexpected HTTP statuses fail the run instead of being counted as conflicts.
Random-crowd results are in the JSON `crowd` field, separate from overlap `records`.
To return to overlap mode, remove `MEASUREMENT_SCENARIO` or set it to `overlap`.

The generator also supports 10,000 users. For the 10,000-user / same 100-seat
scenario, set `MEASUREMENT_USERS` to `10000` and `MEASUREMENT_SEED` to `20261215`.
The sender allows up to the selected user count in sockets; no concurrency cap
is silently lowered. The server configuration stays unchanged. Client dispatch
and flush windows must be reported: offering 10,000 requests does not guarantee
10,000 simultaneously executing server transactions. Integrity checks and
transport/HTTP outcome checks are recorded separately so overload errors cannot
be relabeled as expected conflicts or hidden behind a consistency pass.

Sender/generator tests:

    npm test --prefix loadtest

## Isolated Environment

Optional PowerShell overrides:

    $env:MEASUREMENT_TRIALS = '1000'
    $env:MEASUREMENT_PORT = '18984'
    node loadtest/measure-batch-hold.mjs

The harness builds the current reservation-service source and starts a random,
isolated Compose project. PostgreSQL and Redis publish random loopback-only ports
and have no shared volumes. The test API also binds only to loopback. PostgreSQL
and Redis credentials are generated in memory;
existing env files, databases, Kafka, payment providers and mail are not used.
The harness removes its containers, network and anonymous volumes in `finally`.
An externally killed process may need manual cleanup of the project printed in
its JSON evidence. Do not remove unrelated projects or volumes.

Version 2 keeps a PostgreSQL connection and a Redis connection open, bulk-seeds
all independent trial fixtures once, and checks each completed pair with one SQL
snapshot query plus Redis MGET. Docker CLI processes are used only for container
lifecycle and one-time metadata, not per trial. It does not replace the real API,
mock DB/Redis, skip per-trial verification, or increase the per-trial concurrency.
The old INFO/KEYS diagnostics are omitted because they are not correctness checks.
`setupDurationMs` includes startup/connection/fixture work; `competitionDurationMs`
includes HTTP requests AND per-trial verification. Neither is API response latency.

Raw evidence, including failed runs, is written to ignored
`loadtest/results/tw-hold-measure-<random>.json`. A nonzero exit means the run is
not successful. Assertions stop the run at the first detected mismatch; do not
count planned trials as completed trials.

## What Is Tested

- The real `POST /api/v1/reservations/hold/batch` service endpoint, using trusted
  gateway identity headers in a private test environment.
- Two different users request A/B and B/C, released in one Node event-loop turn.
  Every other trial reverses selection order. Each trial uses new seats, game and
  users; it does not wait for or reset previous leases.
- Exactly one HTTP 200 and one HTTP 409, with the winner returning both seats.
- Exactly the winner's two active DB holds, one owner for shared B, and no hold
  for the loser. Both catalog and inventory must match the expected seat states.
- Exactly the winner's two Redis leases; the loser's nonshared seat stays free.
- Separate controls: non-overlapping pairs both succeed; a Redis-only conflicting
  lease rejects a batch without creating its other key; an existing DB/Redis hold
  rejects another user's batch without partial changes.

This is a correctness experiment with two competing requests per trial, NOT 200
simultaneous users, a throughput benchmark, production reliability measurement,
full browser/queue E2E, or a Kafka/PG fault-injection test. Client dispatch skew
is recorded, but it is not proof of identical server arrival times or server-side
transaction overlap. No prewarming or dedicated host isolation is used, so HTTP
durations are diagnostics, not an advertised latency/SLA.

## Match The Portfolio To The Implementation

The current MSA path locks catalog rows in seat-ID order, validates every seat,
then uses a Redis Lua script to create user-bound hold leases and inserts holds
in one DB transaction. Successful Redis leases remain until release/expiry.

The legacy backend `ReservationService` instead uses UUID request-token mutexes
before DB validation and releases them after transaction completion. Results from
this harness must NOT be used to claim that the legacy UUID-mutex path was tested.
If using these measurements, update the portfolio diagram and locking explanation
to the MSA path above. The test does not prove crash-atomicity between Redis and
PostgreSQL; process crashes, connection loss, commit-time failures and lease expiry
during processing require separate fault-injection scenarios.
