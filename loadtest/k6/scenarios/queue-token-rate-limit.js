import { Rate, Counter, Trend } from 'k6/metrics';
import {
  ensureAccessToken,
  issueQueueToken,
} from '../lib/runtime.js';

function toNumber(value, fallback) {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}

const queueTokenSuccessRate = new Rate('queue_token_success_rate');
const queueToken429Count = new Counter('queue_token_429_count');
const queueTokenUnexpectedCount = new Counter('queue_token_unexpected_count');
const queueTokenLatencyMs = new Trend('queue_token_latency_ms', true);

const state = {
  email: null,
  accessToken: null,
};

export const options = {
  scenarios: {
    queue_token_burst: {
      executor: 'constant-arrival-rate',
      rate: toNumber(__ENV.QUEUE_ISSUE_RATE_PER_SEC, 20),
      timeUnit: '1s',
      duration: __ENV.QUEUE_ISSUE_DURATION || '2m',
      preAllocatedVUs: toNumber(__ENV.QUEUE_ISSUE_PREALLOCATED_VUS, 30),
      maxVUs: toNumber(__ENV.QUEUE_ISSUE_MAX_VUS, 100),
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.15'],
    http_req_duration: ['p(95)<1200', 'p(99)<2200'],
    queue_token_success_rate: ['rate>0.70'],
    queue_token_latency_ms: ['p(95)<700'],
  },
};

export default function queueTokenRateLimitScenario() {
  const accessToken = ensureAccessToken(state);
  const queueResult = issueQueueToken(accessToken);

  queueTokenLatencyMs.add(queueResult.response.timings.duration);

  if (queueResult.response.status === 200) {
    queueTokenSuccessRate.add(true);
    return;
  }

  queueTokenSuccessRate.add(false);
  if (queueResult.response.status === 429) {
    queueToken429Count.add(1);
    return;
  }

  queueTokenUnexpectedCount.add(1);
}

