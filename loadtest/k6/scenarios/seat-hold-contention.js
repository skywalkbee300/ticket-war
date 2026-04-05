import http from 'k6/http';
import { Rate, Counter } from 'k6/metrics';
import {
  ensureAccessToken,
  issueQueueToken,
  fetchSeatList,
  extractAvailableSeatIds,
  pickSeatId,
  bestEffortReleaseHold,
  jsonHeaders,
  gameId,
  baseUrl,
} from '../lib/runtime.js';

function toNumber(value, fallback) {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}

const holdSuccessRate = new Rate('hold_success_rate');
const holdConflictRate = new Rate('hold_conflict_rate');
const hold429Count = new Counter('hold_429_count');
const holdUnexpectedCount = new Counter('hold_unexpected_count');
const queueIssueBlockedCount = new Counter('hold_queue_issue_blocked_count');
const holdReleaseFailureCount = new Counter('hold_release_failure_count');
const noSeatCount = new Counter('hold_no_seat_count');

const state = {
  email: null,
  accessToken: null,
};

export const options = {
  scenarios: {
    seat_hold_contention: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: __ENV.HOLD_RAMP_UP || '30s', target: toNumber(__ENV.HOLD_TARGET_VUS, 30) },
        { duration: __ENV.HOLD_STEADY || '2m', target: toNumber(__ENV.HOLD_TARGET_VUS, 30) },
        { duration: __ENV.HOLD_RAMP_DOWN || '30s', target: 0 },
      ],
      gracefulRampDown: '20s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.20'],
    http_req_duration: ['p(95)<1500', 'p(99)<2500'],
    hold_success_rate: ['rate>0.10'],
    hold_conflict_rate: ['rate<0.85'],
  },
};

export default function seatHoldContentionScenario() {
  const accessToken = ensureAccessToken(state);
  const queueResult = issueQueueToken(accessToken);
  if (queueResult.response.status !== 200 || !queueResult.token) {
    queueIssueBlockedCount.add(1);
    holdSuccessRate.add(false);
    holdConflictRate.add(false);
    return;
  }

  const seatResponse = fetchSeatList(accessToken);
  if (seatResponse.response.status !== 200) {
    holdSuccessRate.add(false);
    holdConflictRate.add(false);
    noSeatCount.add(1);
    return;
  }

  const hotSeatPoolSize = toNumber(__ENV.HOLD_HOT_SEAT_POOL_SIZE, 20);
  const availableSeatIds = extractAvailableSeatIds(seatResponse.seats, hotSeatPoolSize);
  const targetSeatId = pickSeatId(availableSeatIds);

  if (!targetSeatId) {
    holdSuccessRate.add(false);
    holdConflictRate.add(false);
    noSeatCount.add(1);
    return;
  }

  const holdResponse = http.post(
    `${baseUrl}/api/v1/reservations/hold`,
    JSON.stringify({
      gameId,
      seatId: targetSeatId,
    }),
    {
      headers: jsonHeaders(accessToken, {
        [queueResult.tokenHeaderName]: queueResult.token,
      }),
    },
  );

  holdConflictRate.add(holdResponse.status === 409);

  if (holdResponse.status === 200) {
    holdSuccessRate.add(true);
    const holdBody = holdResponse.json();
    const reservationId = holdBody?.reservationId;
    if (reservationId) {
      const releaseResponse = bestEffortReleaseHold(accessToken, reservationId);
      if (releaseResponse.status !== 204) {
        holdReleaseFailureCount.add(1);
      }
    }
    return;
  }

  holdSuccessRate.add(false);
  if (holdResponse.status === 429) {
    hold429Count.add(1);
    return;
  }
  if (holdResponse.status === 409) {
    return;
  }

  holdUnexpectedCount.add(1);
}

