# MSA Gateway Operational Independence v1

이 문서는 MSA v1 completion을 위해 gateway, internal API, service independent operation, rollback, verification 기준을 한 곳에 고정한다.

## Gateway Profiles

**local gateway profile**

- 파일: `gateway/nginx.conf`
- 목적: 로컬 개발, PR smoke, internal service 직접 검증
- `/api/**`, `/ws/**`, frontend route는 backend/frontend로 전달한다.
- `/internal/notifications/**`, `/internal/reports/**`, `/internal/payments/**`, `/internal/reservations/**`, `/internal/tickets/**`는 로컬 검증 편의를 위해 gateway에 존재한다.
- local mode에서도 token을 설정하면 각 service의 `InternalApiTokenFilter`가 `X-Internal-Service-Token`을 검증한다.

**public gateway profile**

- 파일: `gateway/nginx.public.conf`
- compose override: `docker-compose.gateway-public.yml`
- 목적: production-like rehearsal, public ingress 정책 검증
- public gateway는 `/api/**`, `/ws/**`, frontend route만 노출한다.
- `/internal`과 `/internal/**`는 public gateway에서 `404`로 차단한다.
- public gateway config에는 `notification_upstream`, `reporting_upstream`, `payment_upstream`, `reservation_upstream`, `ticket_upstream`을 두지 않는다.
- public gateway compose override는 internal service의 host port publish를 `ports: !reset []`로 제거해 gateway 우회 접근을 막는다.

실행 예시:

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml -f docker-compose.gateway-public.yml up -d --build gateway
```

## Internal API Exposure

- Internal API exposure는 public ingress가 아니라 compose network 또는 private network를 기본 경로로 한다.
- production-like public profile에서는 internal service port를 host에 publish하지 않는다.
- service-to-service 호출은 backend internal service client가 담당한다.
- token header 기본값은 `X-Internal-Service-Token`이다.
- token이 비어 있는 것은 local mode에서만 허용한다.
- msa-dev mode와 production-like mode에서는 token 누락, 빈 값, 불일치가 차단되어야 한다.

## Gateway Route Rollback

Gateway route rollback 기준:

1. 사용자-facing route는 기본적으로 backend facade로 유지한다.
2. service 직접 route cutover를 적용하기 전에는 backend feature flag로 runtime responsibility만 전환한다.
3. service 장애가 발생하면 `MSA_TICKET_ENABLED -> MSA_RESERVATION_ENABLED -> MSA_PAYMENT_ENABLED` 순서로 off 한다.
4. public gateway는 `/internal/**` 차단을 유지한다.
5. 로컬 smoke가 필요하면 local gateway profile로만 internal route를 열어 확인한다.

## Service Independent Operation

각 MSA service는 아래 기준을 만족해야 한다.

- 독립 Dockerfile을 가진다.
- `GET /api/v1/health`를 제공한다.
- `/internal/**`는 `InternalApiTokenFilter`로 보호한다.
- `com.ticketwar.msa-ready=true` compose label을 가진다.
- healthcheck는 `condition: service_healthy`의 기준으로 사용된다.
- service별 CI matrix에서 `spotlessCheck test`를 통과한다.
- service별 Docker image build 검증을 통과한다.

서비스 목록:

- `notification-service`
- `reporting-service`
- `payment-service`
- `reservation-service`
- `ticket-service`

## Trace, Timeout, and Failure Policy

- gateway는 `X-Trace-Id`가 없으면 nginx `$request_id`를 fallback trace id로 전달한다.
- backend는 internal service client 호출 시 trace id를 유지한다.
- 기본 timeout은 `INTERNAL_SERVICE_CONNECT_TIMEOUT=2s`, `INTERNAL_SERVICE_READ_TIMEOUT=5s`다.
- 상태 전이 요청은 무리한 즉시 retry보다 outbox, inbox, dedupe key, 수동 복구를 우선한다.
- event/Saga 실패는 `domain_event_consumer_inbox`와 payment outbox `last_error`에서 확인한다.

## MSA v1 Completion

이 단계에서 프로젝트는 아래 상태로 설명한다.

- gateway, backend, frontend, 5개 MSA service가 compose에서 함께 실행된다.
- payment/reservation/ticket runtime responsibility는 feature flag로 전환 가능하다.
- direct DB JOIN debt는 snapshot/projection 기준으로 관리된다.
- event/Saga transition은 outbox/inbox 기반으로 추적 가능하다.
- public gateway는 internal API를 노출하지 않는다.
- release candidate preflight가 gateway, MSA readiness, service quality, DB ownership, event/Saga, ops/security/CI 계약을 함께 검사한다.

한계:

- 아직 완전한 broker 기반 event relay는 아니다.
- 아직 서비스별 물리 DB 완전 분리는 아니다.
- 일부 사용자-facing API는 backend facade를 통해 유지된다.

## Verification

빠른 gateway 운영 독립성 검사:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa/check-gateway-operational-independence.ps1
```

MSA 최종 운영/보안/CI 검사:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa/check-msa-ops-security-ci-finalization.ps1
```

릴리즈 후보 preflight:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1
```
