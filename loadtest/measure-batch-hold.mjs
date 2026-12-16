import assert from 'node:assert/strict';
import { randomBytes } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';
import { performance } from 'node:perf_hooks';
import pg from 'pg';
import { createClient } from 'redis';
import { createCrowdPlan, sendCrowd, summarizeCrowd } from './crowd-hold.mjs';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const trials = Number(process.env.MEASUREMENT_TRIALS ?? 1000);
assert(Number.isInteger(trials) && trials >= 1 && trials <= 1000);
const scenario = process.env.MEASUREMENT_SCENARIO ?? 'overlap';
assert(['overlap', 'random-crowd'].includes(scenario));
const users = Number(process.env.MEASUREMENT_USERS ?? 1000);
const seatCount = Number(process.env.MEASUREMENT_SEATS ?? 100);
const seed = Number(process.env.MEASUREMENT_SEED ?? 20261209);
assert(Number.isInteger(seatCount) && seatCount >= 2 && seatCount <= 1000);
const crowdGame = 900000;
const crowdSeats = Array.from({ length: seatCount }, (_, i) => 9000000 + i + 1);
const crowdPlan = scenario === 'random-crowd' ? createCrowdPlan(users, crowdSeats, seed) : null;
const port = Number(process.env.MEASUREMENT_PORT ?? 18984);
assert(Number.isInteger(port) && port >= 1024 && port <= 65535);
const project = `tw-hold-measure-${randomBytes(5).toString('hex')}`;
const env = { ...process.env, MEASUREMENT_PORT: String(port),
  MEASUREMENT_PASSWORD: randomBytes(24).toString('hex'),
  MEASUREMENT_TOKEN: randomBytes(24).toString('hex') };
const composeArgs = ['compose', '-p', project, '-f', 'loadtest/compose.hold-measurement.yml'];
const records = [];
const report = { startedAt: new Date().toISOString(), project,
  trials: scenario === 'overlap' ? trials : 1,
  harnessVersion: 3, scenario,
  scope: 'Isolated reservation-service HTTP + PostgreSQL + Redis; trusted gateway headers; no queue, PG or Kafka',
  records };
const resultPath = resolve(root, `loadtest/results/${project}.json`);
let database;
let cache;
let interrupted = false;
process.once('SIGINT', () => { interrupted = true; });
process.once('SIGTERM', () => { interrupted = true; });
function run(args, input, live = false) {
  const result = spawnSync('docker', [...composeArgs, ...args], {
    cwd: root, env, encoding: 'utf8', input, timeout: 900000,
    maxBuffer: 16 * 1024 * 1024, stdio: live ? 'inherit' : 'pipe',
  });
  if (result.error || result.status !== 0) {
    throw new Error(`Docker command failed (${args[0]}): ${result.error?.message ?? result.stderr ?? result.status}`);
  }
  return (result.stdout ?? '').trim();
}
const sql = async (query, values = []) => (await database.query(query, values)).rows;
const key = (seat) => `reservation:hold:seat:${seat}`;
async function request(gameId, user, seats) {
  const start = performance.now();
  const response = await fetch(`http://127.0.0.1:${port}/api/v1/reservations/hold/batch`, {
    method: 'POST', signal: AbortSignal.timeout(15000),
    headers: { 'Content-Type': 'application/json',
      'X-Gateway-Service-Token': env.MEASUREMENT_TOKEN,
      'X-Authenticated-User-Id': String(user), 'X-Authenticated-User-Role': 'USER',
      'X-Authenticated-Game-Id': String(gameId) },
    body: JSON.stringify({ gameId, seatIds: seats, ticketType: 'ADULT', deliveryMethod: 'MOBILE_QR' }),
  });
  const body = await response.text();
  return { user, seats, status: response.status, startMs: start,
    durationMs: performance.now() - start, body };
}
function fixture(n) {
  const game = 100000 + n, seats = [1, 2, 3, 4].map((s) => game * 10 + s);
  return { game, seats, users: [game * 10 + 5, game * 10 + 6] };
}
async function seedAll() {
  if (scenario === 'random-crowd') {
    await sql(`BEGIN;
      INSERT INTO reservation_seat_catalog(seat_id,game_id,status,price)
      SELECT 9000000+s,${crowdGame},'AVAILABLE',10000 FROM generate_series(1,${seatCount}) s;
      INSERT INTO reservation_seat_inventory(seat_id,status)
      SELECT seat_id,'AVAILABLE' FROM reservation_seat_catalog;
      INSERT INTO reservation_seat_identity(seat_id,game_id,home_team,season_year,starts_at,
        stadium_name,section,row_label,seat_number,source_status)
      SELECT seat_id,game_id,'Measurement Home',2030,'2030-06-01T18:00:00Z',
        'Measurement Park','A','1',CAST(seat_id-9000000 AS INTEGER),'AVAILABLE'
        FROM reservation_seat_catalog; COMMIT;`);
    return;
  }
  // Prepare every independent trial once, without per-trial Docker/psql processes.
  await sql(`BEGIN;
    INSERT INTO reservation_seat_catalog(seat_id,game_id,status,price)
    SELECT (100000+n)*10+s,100000+n,'AVAILABLE',10000
      FROM generate_series(0,${trials + 3}) n CROSS JOIN generate_series(1,4) s;
    INSERT INTO reservation_seat_inventory(seat_id,status)
    SELECT seat_id,'AVAILABLE' FROM reservation_seat_catalog;
    INSERT INTO reservation_seat_identity(seat_id,game_id,home_team,season_year,starts_at,
      stadium_name,section,row_label,seat_number,source_status)
    SELECT seat_id,game_id,'Measurement Home',2030,'2030-06-01T18:00:00Z',
      'Measurement Park','A','1',CAST(seat_id%10 AS INTEGER),'AVAILABLE'
      FROM reservation_seat_catalog; COMMIT;`);
}
async function inspect(game, seats) {
  const [rows, leases] = await Promise.all([sql(`SELECT json_build_object(
    'holds',COALESCE((SELECT json_agg(json_build_object('user',user_id,'seat',seat_id))
      FROM reservations WHERE game_id=$1 AND status IN ('HOLDING','PAYMENT_PENDING')
      AND hold_expires_at>NOW()),'[]'::json),
    'catalog',(SELECT json_agg(json_build_object('seat',seat_id,'status',status))
      FROM reservation_seat_catalog WHERE game_id=$1),
    'inventory',(SELECT json_agg(json_build_object('seat',seat_id,'status',status))
      FROM reservation_seat_inventory WHERE seat_id=ANY($2::bigint[]))) AS state;`,
    [game, seats]), cache.mGet(seats.map(key))]);
  const state = rows[0].state;
  assert.deepEqual(state.catalog.map((row) => row.seat).sort(), [...seats].sort());
  assert.deepEqual(state.inventory.map((row) => row.seat).sort(), [...seats].sort());
  return { db: state, redis: Object.fromEntries(seats.map((s, i) => [s, leases[i] ?? ''])) };
}
function verifyState(state, expected, extraRedis = {}) {
  const expectedPairs = expected.map(({ user, seat }) => `${user}:${seat}`).sort();
  assert.deepEqual(state.db.holds.map(({ user, seat }) => `${user}:${seat}`).sort(), expectedPairs);
  for (const row of state.db.catalog) {
    const owner = expected.find((x) => x.seat === row.seat)?.user;
    assert.equal(row.status, owner ? 'HELD' : 'AVAILABLE');
    assert.equal(state.db.inventory.find((x) => x.seat === row.seat).status, row.status);
    assert.equal(state.redis[row.seat], String(owner ?? extraRedis[row.seat] ?? ''));
  }
}
async function runCrowd() {
  report.crowd = { users, seatCount, seed, game: crowdGame,
    theoreticalMaximumSuccesses: Math.floor(seatCount / 2), retryCount: 0 };
  const burst = await sendCrowd({
    url: `http://127.0.0.1:${port}/api/v1/reservations/hold/batch`,
    token: env.MEASUREMENT_TOKEN, game: crowdGame, plan: crowdPlan,
  });
  Object.assign(report.crowd, burst);
  const state = await inspect(crowdGame, crowdSeats);
  report.crowd.state = state;
  const summary = summarizeCrowd(burst.responses);
  const expected = burst.responses.filter((r) => !r.error && r.status === 200)
    .flatMap((r) => r.seats.map((seat) => ({ seat, user: r.user })));
  summary.activeHolds = state.db.holds.length;
  summary.duplicateSeatCount = new Set(state.db.holds
    .filter((row, i, all) => all.some((other, j) => i !== j && other.seat === row.seat))
    .map((row) => row.seat)).size;
  summary.failedRequestsWithHolds = burst.responses.filter((r) => (r.error || r.status !== 200)
    && state.db.holds.some((hold) => hold.user === r.user)).length;
  summary.redisMismatchSeats = crowdSeats.filter((seat) => state.redis[seat]
    !== String(expected.find((hold) => hold.seat === seat)?.user ?? '')).length;
  summary.availableSeats = state.db.catalog.filter((row) => row.status === 'AVAILABLE').length;
  summary.partialRequestOwners = burst.responses.filter((r) => {
    const owned = state.db.holds.filter((hold) => hold.user === r.user);
    return owned.length !== 0 && (owned.length !== 2
      || owned.some((hold) => !r.seats.includes(hold.seat)));
  }).length;
  summary.failedRequestsWithRedisLeases = burst.responses.filter((r) => (r.error || r.status !== 200)
    && Object.values(state.redis).includes(String(r.user))).length;
  report.crowd.summary = summary;
  report.crowd.integrityPassed = false;
  assert.equal(new Set(expected.map((row) => row.seat)).size, expected.length);
  for (const response of burst.responses.filter((r) => !r.error && r.status === 200)) {
    const body = JSON.parse(response.body);
    assert.equal(body.gameId, crowdGame);
    assert.deepEqual(body.holds.map((h) => h.seatId).sort(), [...response.seats].sort());
  }
  verifyState(state, expected);
  report.crowd.integrityPassed = true;
  assert.equal(summary.networkErrors, 0, 'Transport failure is not a normal seat conflict');
  assert.equal(summary.unexpectedHttp, 0, 'Unexpected HTTP status is not a normal seat conflict');
  assert.equal(summary.succeeded + summary.conflicted, users);
  assert(summary.succeeded > 0 && summary.succeeded <= Math.floor(seatCount / 2));
  report.crowd.passed = true;
  console.log(`Crowd ${users} users / ${seatCount} seats: ${summary.succeeded} succeeded, `
    + `${summary.conflicted} conflicted, consistency checks passed`);
}
try {
  const setupStarted = performance.now();
  report.commit = spawnSync('git', ['rev-parse', 'HEAD'], { cwd: root, encoding: 'utf8' }).stdout.trim();
  report.trackedDiff = spawnSync('git', ['diff', '--stat'], { cwd: root, encoding: 'utf8' }).stdout.trim();
  run(['up', '-d', '--build', '--wait', '--wait-timeout', '180'], undefined, true);
  for (let attempt = 0; ; attempt++) {
    try {
      const response = await fetch(`http://127.0.0.1:${port}/actuator/health`, { signal: AbortSignal.timeout(2000) });
      if (response.ok) break;
    } catch { /* Application starts after the container becomes running. */ }
    if (attempt >= 90) throw new Error('Reservation health timed out');
    await new Promise((resolve) => setTimeout(resolve, 1000));
  }
  const publishedPort = (service, internalPort) => {
    const address = run(['port', service, String(internalPort)]);
    const match = /^127\.0\.0\.1:(\d+)$/.exec(address);
    assert(match, 'Measurement databases must bind only to loopback');
    return Number(match[1]);
  };
  database = new pg.Client({ host: '127.0.0.1', port: publishedPort('postgres', 5432),
    user: 'measurement', database: 'hold_measurement', password: env.MEASUREMENT_PASSWORD,
    connectionTimeoutMillis: 5000, query_timeout: 15000, statement_timeout: 15000 });
  cache = createClient({ socket: { host: '127.0.0.1', port: publishedPort('redis', 6379),
    connectTimeout: 5000, reconnectStrategy: false }, password: env.MEASUREMENT_PASSWORD });
  report.connectionErrors = [];
  database.on('error', (error) => report.connectionErrors.push(error.message));
  cache.on('error', (error) => report.connectionErrors.push(error.message));
  await Promise.all([database.connect(), cache.connect()]);
  assert.equal((await sql('SELECT COUNT(*)::int AS count FROM reservations'))[0].count, 0);
  assert.equal(await cache.dbSize(), 0);
  report.postgresVersion = (await sql('SELECT version() AS version'))[0].version;
  report.redisVersion = (await cache.info('server')).split('\n').find((x) => x.startsWith('redis_version:'))?.trim();
  report.images = run(['images', '--format', 'json']);
  await seedAll();
  report.setupDurationMs = performance.now() - setupStarted;
  const competitionStarted = performance.now();
  if (scenario === 'random-crowd') {
    await runCrowd();
    report.competitionDurationMs = performance.now() - competitionStarted;
  } else {
    for (let n = 0; n < trials; n++) {
      if (interrupted) throw new Error('Measurement interrupted; incomplete run is not a passing result');
      const { game, seats: [a, b, c, d], users } = fixture(n);
      // Both requests are released in the same event-loop turn. This is not a server-side barrier.
      const selections = n % 2 ? [[c, b], [b, a]] : [[a, b], [b, c]];
      const responses = await Promise.all(users.map((user, i) => request(game, user, selections[i])));
      const record = { scenario: 'overlap', trial: n + 1, game, responses,
        dispatchSkewMs: Math.abs(responses[0].startMs - responses[1].startMs),
        state: await inspect(game, [a, b, c, d]) };
      records.push(record);
      assert.deepEqual(responses.map((r) => r.status).sort(), [200, 409]);
      const winner = responses.find((r) => r.status === 200);
      const body = JSON.parse(winner.body);
      assert.deepEqual(body.holds.map((h) => h.seatId).sort(), [...winner.seats].sort());
      verifyState(record.state, winner.seats.map((seat) => ({ seat, user: winner.user })));
      record.passed = true;
      if ((n + 1) % 100 === 0 || n + 1 === trials) console.log(`Overlap ${n + 1}/${trials}: passed`);
    }
    report.competitionDurationMs = performance.now() - competitionStarted;
    for (const scenario of ['non-overlap', 'redis-conflict', 'existing-hold']) {
      const { game, seats: [a, b, c, d], users: [u1, u2] } = fixture(records.length + 1);
      let expected, responses;
      const extraRedis = {};
      if (scenario === 'non-overlap') {
        responses = await Promise.all([request(game, u1, [a, b]), request(game, u2, [c, d])]);
        assert.deepEqual(responses.map((r) => r.status), [200, 200]);
        expected = [{ user: u1, seat: a }, { user: u1, seat: b }, { user: u2, seat: c }, { user: u2, seat: d }];
      } else {
        if (scenario === 'redis-conflict') {
          await cache.set(key(b), String(u2), { EX: 480 });
          expected = []; extraRedis[b] = u2;
        } else {
          assert.equal((await request(game, u2, [b])).status, 200);
          expected = [{ user: u2, seat: b }];
        }
        responses = [await request(game, u1, [a, b])];
        assert.equal(responses[0].status, 409);
      }
      const record = { scenario, game, responses, state: await inspect(game, [a, b, c, d]) };
      records.push(record);
      verifyState(record.state, expected, extraRedis);
      record.passed = true;
    }
  }
  assert.deepEqual(report.connectionErrors, []);
  report.passed = true;
} catch (error) {
  report.passed = false;
  report.error = error.stack;
  process.exitCode = 1;
  console.error(error.message);
} finally {
  const closed = await Promise.allSettled([
    database?.end(), cache?.isOpen ? cache.quit() : undefined,
  ]);
  if (closed.some((result) => result.status === 'rejected')) {
    report.connectionCleanupFailed = true;
    process.exitCode = 1;
  }
  report.finishedAt = new Date().toISOString();
  mkdirSync(dirname(resultPath), { recursive: true });
  writeFileSync(resultPath, JSON.stringify(report, null, 2) + '\n');
  console.log(`Evidence: ${resultPath}`);
  // This random Compose project has no shared volumes or existing service containers.
  try { run(['down', '--volumes', '--remove-orphans'], undefined, true); }
  catch (error) { console.error(`Cleanup failed for ${project}: ${error.message}`); process.exitCode = 1; }
}
