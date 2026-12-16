import assert from 'node:assert/strict';
import { test } from 'node:test';
import http from 'node:http';
import { createCrowdPlan, sendCrowd, summarizeCrowd } from './crowd-hold.mjs';

test('1,000 distinct users each select two distinct seats reproducibly', () => {
  const seats = Array.from({ length: 100 }, (_, i) => i + 1);
  const plan = createCrowdPlan(1000, seats, 20261209);
  assert.deepEqual(plan, createCrowdPlan(1000, seats, 20261209));
  assert.notDeepEqual(plan, createCrowdPlan(1000, seats, 20261210));
  assert.equal(new Set(plan.map((r) => r.user)).size, 1000);
  assert.equal(new Set(plan.flatMap((r) => r.seats)).size, 100);
  for (const request of plan) {
    assert.equal(request.seats.length, 2);
    assert.notEqual(request.seats[0], request.seats[1]);
    assert(request.seats.every((seat) => seats.includes(seat)));
  }
});

test('invalid seeds and repeated seat identities are rejected', () => {
  assert.throws(() => createCrowdPlan(1000, [1, 2], 0));
  assert.throws(() => createCrowdPlan(1000, [1, 1], 1));
  assert.throws(() => createCrowdPlan(10001, [1, 2], 1));
});

test('10,000 distinct users select two distinct seats from the same 100 seats', () => {
  const seats = Array.from({ length: 100 }, (_, i) => i + 1);
  const plan = createCrowdPlan(10000, seats, 20261215);
  assert.equal(plan.length, 10000);
  assert.equal(new Set(plan.map((r) => r.user)).size, 10000);
  assert.equal(new Set(plan.flatMap((r) => r.seats)).size, 100);
  assert(plan.every((r) => r.seats.length === 2 && r.seats[0] !== r.seats[1]
    && r.seats.every((seat) => seats.includes(seat))));
});

test('conflicts are separate from HTTP and transport failures', () => {
  const result = summarizeCrowd([
    { status: 200, durationMs: 1 }, { status: 409, durationMs: 2 },
    { status: 500, durationMs: 3 }, { error: 'timeout', durationMs: 4 },
  ]);
  assert.equal(result.succeeded, 1);
  assert.equal(result.conflicted, 1);
  assert.equal(result.unexpectedHttp, 1);
  assert.equal(result.networkErrors, 1);
});

test('HTTP burst records every response, including delayed responses', async () => {
  const server = http.createServer((req, res) => {
    req.resume();
    req.on('end', () => setTimeout(() => { res.writeHead(409); res.end('{}'); }, 20));
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  try {
    const { responses, timing } = await sendCrowd({
      url: `http://127.0.0.1:${server.address().port}/hold`, token: 'unit-test', game: 1,
      plan: createCrowdPlan(20, [1, 2, 3], 1),
    });
    assert.equal(responses.length, 20);
    assert(responses.every((r) => r.status === 409 && !r.error));
    assert.equal(timing.maxClientOutstanding, 20);
    assert.equal(timing.flushedRequestCount, 20);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('a client deadline is recorded as a transport failure, not a conflict', async () => {
  const server = http.createServer((req) => req.resume());
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  try {
    const { responses } = await sendCrowd({
      url: `http://127.0.0.1:${server.address().port}/hold`, token: 'unit-test', game: 1,
      plan: createCrowdPlan(1, [1, 2], 1), timeoutMs: 30,
    });
    const summary = summarizeCrowd(responses);
    assert.equal(summary.networkErrors, 1);
    assert.equal(summary.conflicted, 0);
    assert.match(responses[0].error, /deadline/);
  } finally {
    server.closeAllConnections();
    await new Promise((resolve) => server.close(resolve));
  }
});
