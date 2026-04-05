import http from 'k6/http';
import exec from 'k6/execution';

export const baseUrl = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
export const gameId = Number(__ENV.GAME_ID || '1');
export const userPassword = __ENV.USER_PASSWORD || 'Passw0rd!';
export const userEmailDomain = __ENV.USER_EMAIL_DOMAIN || 'load.test';
export const runId = __ENV.RUN_ID || `${Date.now()}`;
export const queueTokenHeaderFallback = __ENV.QUEUE_TOKEN_HEADER || 'X-Queue-Token';
export const captchaToken = __ENV.CAPTCHA_TOKEN || '';
export const captchaHeader = __ENV.CAPTCHA_HEADER || 'X-Captcha-Token';

function vuId() {
  return exec.vu.idInTest || 0;
}

function iterationId() {
  return exec.scenario.iterationInTest || 0;
}

export function jsonHeaders(accessToken, extraHeaders = {}) {
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    'User-Agent': 'ticket-war-k6/1.0',
    ...extraHeaders,
  };

  if (accessToken) {
    headers.Authorization = `Bearer ${accessToken}`;
  }

  return headers;
}

export function parseJson(response) {
  try {
    return response.json();
  } catch (error) {
    return null;
  }
}

export function selectRandom(items) {
  if (!items || items.length === 0) {
    return null;
  }
  return items[Math.floor(Math.random() * items.length)];
}

export function buildVuEmail(prefix = 'k6-user') {
  return `${prefix}-${runId}-vu${vuId()}@${userEmailDomain}`;
}

export function buildIdempotencyKey(prefix = 'k6') {
  return `${prefix}-${runId}-vu${vuId()}-it${iterationId()}`;
}

export function ensureAccessToken(state) {
  if (state.accessToken) {
    return state.accessToken;
  }

  if (!state.email) {
    state.email = buildVuEmail();
  }

  const signupResponse = http.post(
    `${baseUrl}/api/v1/auth/signup`,
    JSON.stringify({
      email: state.email,
      password: userPassword,
    }),
    { headers: jsonHeaders(null) },
  );

  if (signupResponse.status !== 201 && signupResponse.status !== 409) {
    throw new Error(`Signup failed with status=${signupResponse.status}`);
  }

  const loginResponse = http.post(
    `${baseUrl}/api/v1/auth/login`,
    JSON.stringify({
      email: state.email,
      password: userPassword,
    }),
    { headers: jsonHeaders(null) },
  );

  if (loginResponse.status !== 200) {
    throw new Error(`Login failed with status=${loginResponse.status}`);
  }

  const loginBody = parseJson(loginResponse);
  if (!loginBody || !loginBody.accessToken) {
    throw new Error('Login response has no accessToken');
  }

  state.accessToken = loginBody.accessToken;
  return state.accessToken;
}

export function issueQueueToken(accessToken) {
  const headers = jsonHeaders(accessToken);
  if (captchaToken) {
    headers[captchaHeader] = captchaToken;
  }

  const response = http.post(
    `${baseUrl}/api/v1/queue/token`,
    JSON.stringify({ gameId }),
    { headers },
  );
  const body = parseJson(response);

  return {
    response,
    token: body?.queueToken ?? null,
    tokenHeaderName: body?.tokenHeaderName ?? queueTokenHeaderFallback,
  };
}

export function fetchSeatList(accessToken) {
  const response = http.get(`${baseUrl}/api/v1/games/${gameId}/seats`, {
    headers: jsonHeaders(accessToken),
  });
  const body = parseJson(response);

  return {
    response,
    seats: body?.seats ?? [],
  };
}

export function extractAvailableSeatIds(seats, limit = 0) {
  const available = seats.filter((seat) => seat.status === 'AVAILABLE').map((seat) => seat.seatId);
  if (limit > 0) {
    return available.slice(0, limit);
  }
  return available;
}

export function pickSeatId(seatIds) {
  if (!seatIds || seatIds.length === 0) {
    return null;
  }
  const index = (iterationId() + vuId()) % seatIds.length;
  return seatIds[index];
}

export function bestEffortReleaseHold(accessToken, reservationId) {
  return http.del(`${baseUrl}/api/v1/reservations/${reservationId}/hold`, null, {
    headers: jsonHeaders(accessToken),
  });
}

export function bestEffortFailPayment(accessToken, paymentRequestId) {
  return http.post(
    `${baseUrl}/api/v1/payments/${paymentRequestId}/fail`,
    JSON.stringify({ reason: 'k6 cleanup fail' }),
    { headers: jsonHeaders(accessToken) },
  );
}

