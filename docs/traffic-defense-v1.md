# 트래픽 방어 정책 v1

## 목적

- 예매 핵심 API에 대해 봇/과도 요청을 사전 차단합니다.
- 대기열 토큰의 1회성 정책을 강제합니다.
- 트래픽 방어 실패 응답을 `429`로 표준화합니다.

## 보호 대상 API

- `POST /api/v1/queue/token`
- `POST /api/v1/reservations/hold`
- `POST /api/v1/payments/entry`
- `POST /api/v1/payments/entry/batch`

## 정책

### 1) 대기열 토큰 검증

- `hold`, `payments/entry`, `payments/entry/batch`는 `X-Queue-Token` 헤더 필수
- 토큰은 만료 시 즉시 차단
- 토큰은 1회 소비 후 재사용 불가

### 2) Rate Limit

- 일반 보호 API: `rate-limit-per-minute-by-ip`, `rate-limit-per-minute-by-user`
- 토큰 발급 API: `queue-token-issue-rate-limit-per-minute-by-ip`, `queue-token-issue-rate-limit-per-minute-by-user`

### 3) 봇 패턴 차단 v1

- User-Agent 누락 요청 차단
- User-Agent가 차단 키워드(`curl`, `selenium`, `playwright` 등)와 일치하면 차단
- 차단 키워드는 설정으로 조정 가능

### 4) CAPTCHA 검증

- `app.traffic.captcha-enabled=true`일 때 `POST /api/v1/queue/token`에서 CAPTCHA 검증 수행
- 요청 헤더: `X-Captcha-Token` (기본)
- 검증 URL 기본값: `https://hcaptcha.com/siteverify`

## 에러 코드 (429 표준화)

- `QUEUE_REQUIRED`
- `QUEUE_CAPACITY_EXCEEDED`
- `QUEUE_TOKEN_INVALID`
- `QUEUE_TOKEN_EXPIRED`
- `QUEUE_TOKEN_REUSED`
- `RATE_LIMITED`
- `BOT_PATTERN_DETECTED`
- `CAPTCHA_REQUIRED`
- `CAPTCHA_INVALID`
- `CAPTCHA_VERIFY_FAILED`

## 주요 환경 변수

- `TRAFFIC_GUARD_ENABLED`
- `TRAFFIC_QUEUE_TOKEN_HEADER`
- `TRAFFIC_RATE_LIMIT_PER_MINUTE_BY_IP`
- `TRAFFIC_RATE_LIMIT_PER_MINUTE_BY_USER`
- `TRAFFIC_QUEUE_TOKEN_ISSUE_RATE_LIMIT_PER_MINUTE_BY_IP`
- `TRAFFIC_QUEUE_TOKEN_ISSUE_RATE_LIMIT_PER_MINUTE_BY_USER`
- `TRAFFIC_BOT_PROTECTION_ENABLED`
- `TRAFFIC_BLOCKED_USER_AGENT_KEYWORDS`
- `TRAFFIC_CAPTCHA_ENABLED`
- `TRAFFIC_CAPTCHA_TOKEN_HEADER`
- `TRAFFIC_CAPTCHA_VERIFY_URL`
- `TRAFFIC_CAPTCHA_SECRET`

