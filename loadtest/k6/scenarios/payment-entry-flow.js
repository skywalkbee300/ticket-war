import http from 'k6/http';
import { Rate, Counter } from 'k6/metrics';
import {
  ensureAccessToken,
  issueQueueToken,
  fetchSeatList,
  extractAvailableSeatIds,
  pickSeatId,
  bestEffortFailPayment,
  jsonHeaders,
  gameId,
  baseUrl,
  buildIdempotencyKey,
} from '../lib/runtime.js';

function toNumber(value, fallback) {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}

const paymentEntrySuccessRate = new Rate('payment_entry_success_rate');
const paymentCleanupSuccessRate = new Rate('payment_cleanup_success_rate');
const payment409Count = new Counter('payment_entry_409_count');
const payment429Count = new Counter('payment_entry_429_count');
const paymentUnexpectedCount = new Counter('payment_entry_unexpected_count');
const paymentNoSeatCount = new Counter('payment_entry_no_seat_count');

const state = {
  email: null,
  accessToken: null,
};

export const options = {
  scenarios: {
    payment_entry_flow: {
      executor: 'constant-vus',
      vus: toNumber(__ENV.PAYMENT_ENTRY_VUS, 15),
      duration: __ENV.PAYMENT_ENTRY_DURATION || '2m',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.20'],
    http_req_duration: ['p(95)<1800', 'p(99)<2600'],
    payment_entry_success_rate: ['rate>0.20'],
    payment_cleanup_success_rate: ['rate>0.90'],
  },
};

export default function paymentEntryFlowScenario() {
  const accessToken = ensureAccessToken(state);
  const queueResult = issueQueueToken(accessToken);
  if (queueResult.response.status !== 200 || !queueResult.token) {
    paymentEntrySuccessRate.add(false);
    return;
  }

  const seatResponse = fetchSeatList(accessToken);
  if (seatResponse.response.status !== 200) {
    paymentEntrySuccessRate.add(false);
    paymentNoSeatCount.add(1);
    return;
  }

  const seatPoolSize = toNumber(__ENV.PAYMENT_SEAT_POOL_SIZE, 40);
  const availableSeatIds = extractAvailableSeatIds(seatResponse.seats, seatPoolSize);
  const targetSeatId = pickSeatId(availableSeatIds);
  if (!targetSeatId) {
    paymentEntrySuccessRate.add(false);
    paymentNoSeatCount.add(1);
    return;
  }

  const paymentEntryResponse = http.post(
    `${baseUrl}/api/v1/payments/entry`,
    JSON.stringify({
      gameId,
      seatId: targetSeatId,
      amount: toNumber(__ENV.PAYMENT_AMOUNT, 10000),
      idempotencyKey: buildIdempotencyKey('entry'),
    }),
    {
      headers: jsonHeaders(accessToken, {
        [queueResult.tokenHeaderName]: queueResult.token,
      }),
    },
  );

  if (paymentEntryResponse.status === 200) {
    paymentEntrySuccessRate.add(true);
    const paymentBody = paymentEntryResponse.json();
    const paymentRequestId = paymentBody?.paymentRequestId;
    if (!paymentRequestId) {
      paymentCleanupSuccessRate.add(false);
      paymentUnexpectedCount.add(1);
      return;
    }

    const cleanupResponse = bestEffortFailPayment(accessToken, paymentRequestId);
    paymentCleanupSuccessRate.add(
      cleanupResponse.status === 200 || cleanupResponse.status === 409,
    );
    if (cleanupResponse.status !== 200 && cleanupResponse.status !== 409) {
      paymentUnexpectedCount.add(1);
    }
    return;
  }

  paymentEntrySuccessRate.add(false);
  if (paymentEntryResponse.status === 409) {
    payment409Count.add(1);
    return;
  }
  if (paymentEntryResponse.status === 429) {
    payment429Count.add(1);
    return;
  }

  paymentUnexpectedCount.add(1);
}

