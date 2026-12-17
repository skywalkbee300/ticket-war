import assert from 'node:assert/strict';
import http from 'node:http';
import { performance } from 'node:perf_hooks';

export function createCrowdPlan(users, seats, seed, firstUser = 2000000) {
  assert(Number.isInteger(users) && users > 0 && users <= 10000);
  assert(seats.length >= 2 && new Set(seats).size === seats.length);
  assert(Number.isInteger(seed) && seed > 0 && seed <= 0xffffffff);
  let state = seed >>> 0;
  const random = () => {
    state ^= state << 13;
    state ^= state >>> 17;
    state ^= state << 5;
    return (state >>> 0) / 0x100000000;
  };
  return Array.from({ length: users }, (_, index) => {
    const first = Math.floor(random() * seats.length);
    const other = Math.floor(random() * (seats.length - 1));
    const second = other >= first ? other + 1 : other;
    return { user: firstUser + index, seats: [seats[first], seats[second]] };
  });
}

export async function sendCrowd({ url, token, game, plan, timeoutMs = 60000 }) {
  const agent = new http.Agent({ keepAlive: true, maxSockets: plan.length,
    maxTotalSockets: plan.length });
  const timing = { maxClientOutstanding: 0, maxFlushedOutstanding: 0 };
  let outstanding = 0;
  let flushedOutstanding = 0;
  const started = performance.now();
  try {
    const responses = await Promise.all(plan.map(({ user, seats }) => new Promise((resolve) => {
      const record = { user, seats, startMs: performance.now() - started };
      outstanding++;
      timing.maxClientOutstanding = Math.max(timing.maxClientOutstanding, outstanding);
      const body = JSON.stringify({ gameId: game, seatIds: seats,
        ticketType: 'ADULT', deliveryMethod: 'MOBILE_QR' });
      let settled = false;
      let flushed = false;
      const finish = (error) => {
        if (settled) return;
        settled = true;
        clearTimeout(deadline);
        outstanding--;
        if (flushed) flushedOutstanding--;
        record.durationMs = performance.now() - started - record.startMs;
        if (error) record.error = error.message;
        resolve(record);
      };
      const request = http.request(url, { method: 'POST', agent,
        headers: { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(body),
          'X-Gateway-Service-Token': token, 'X-Authenticated-User-Id': String(user),
          'X-Authenticated-User-Role': 'USER', 'X-Authenticated-Game-Id': String(game) } },
      (response) => {
        record.status = response.statusCode;
        record.firstByteMs = performance.now() - started;
        record.body = '';
        response.setEncoding('utf8');
        response.on('data', (chunk) => { record.body += chunk; });
        response.on('end', () => finish());
        response.on('error', finish);
      });
      const deadline = setTimeout(() => request.destroy(new Error('Client deadline exceeded')), timeoutMs);
      request.on('socket', (socket) => {
        record.socketAssignedMs = performance.now() - started;
        socket.once('connect', () => { record.connectedMs = performance.now() - started; });
      });
      request.on('finish', () => {
        if (settled) return;
        record.flushedMs = performance.now() - started;
        flushed = true;
        flushedOutstanding++;
        timing.maxFlushedOutstanding = Math.max(timing.maxFlushedOutstanding, flushedOutstanding);
      });
      request.on('error', finish);
      request.end(body);
    })));
    timing.durationMs = performance.now() - started;
    timing.dispatchWindowMs = Math.max(...responses.map((r) => r.startMs))
      - Math.min(...responses.map((r) => r.startMs));
    const flushed = responses.filter((r) => r.flushedMs !== undefined).map((r) => r.flushedMs);
    timing.flushedRequestCount = flushed.length;
    timing.flushWindowMs = flushed.length ? Math.max(...flushed) - Math.min(...flushed) : null;
    return { responses, timing };
  } finally {
    agent.destroy();
  }
}

export function summarizeCrowd(responses) {
  const count = (predicate) => responses.filter(predicate).length;
  const durations = responses.map((r) => r.durationMs).sort((a, b) => a - b);
  const percentile = (fraction) => durations[Math.ceil(durations.length * fraction) - 1];
  return { requests: responses.length,
    succeeded: count((r) => !r.error && r.status === 200),
    conflicted: count((r) => !r.error && r.status === 409),
    networkErrors: count((r) => Boolean(r.error)),
    unexpectedHttp: count((r) => !r.error && r.status !== 200 && r.status !== 409),
    latencyMs: { median: percentile(0.5), p95: percentile(0.95),
      p99: percentile(0.99), max: durations.at(-1) } };
}
