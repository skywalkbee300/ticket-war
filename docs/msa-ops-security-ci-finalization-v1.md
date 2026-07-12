# MSA Ops, Security, and CI Finalization v1

이 문서는 MSA v1 구조를 운영 전환 전에 마지막으로 점검하기 위한 기준이다. 목표는 새 기능 추가가 아니라, gateway 노출 정책, internal API 보안, 로컬 compose 실행, CI 품질 게이트, release candidate preflight, rollback 기준이 서로 같은 계약을 바라보게 만드는 것이다.

## Gateway/Internal Route Policy

**local mode**

- `GATEWAY_BIND_ADDRESS=127.0.0.1`을 기본값으로 사용한다.
- `MSA_SERVICE_BIND_ADDRESS=127.0.0.1`로 개별 서비스 host port도 loopback에만 공개한다.
- `/api/**`, `/ws/**`, frontend route는 로컬 gateway를 통해 접근할 수 있다.
- `/internal/notifications/**`, `/internal/reports/**`, `/internal/payments/**`, `/internal/reservations/**`, `/internal/tickets/**`는 로컬 smoke 검증 편의를 위해 gateway에 존재할 수 있다.
- local mode에서도 internal endpoint token은 필수다. 예제 token은 로컬 전용이며 운영 secret으로 사용하지 않는다.
- token이 누락되면 503, 불일치하면 401로 차단한다.

**msa-dev mode**

- 사용자-facing route는 gateway/backend 기준으로 유지한다.
- service-to-service 호출은 compose network 또는 private network DNS를 우선한다.
- `/internal/**`는 public ingress에 직접 노출하지 않는다.
- backend feature flag로 `payment-service`, `reservation-service`, `ticket-service` 런타임 책임 이관 범위를 제어한다.

**production-like mode**

- public gateway는 `/api/**`, `/ws/**`, frontend 정적 route만 노출한다.
- `/internal/**`는 private network, service mesh, 또는 내부 load balancer에서만 접근 가능해야 한다.
- production-like rehearsal은 `gateway/nginx.public.conf`와 `docker-compose.gateway-public.yml`을 사용해 public ingress에서 `/internal`과 `/internal/**`가 `404`로 차단되는지 확인한다.
- production-like rehearsal에서는 internal service의 host port publish를 `ports: !reset []`로 제거해 gateway 우회 접근을 막는다.
- gateway route rollback은 internal route를 public ingress에서 제거하거나 backend-only path로 되돌리는 방식으로 수행한다.

## Internal API Token Policy

- 모든 internal service는 token header를 검사한다.
- 기본 header 이름은 `X-Internal-Service-Token`이다.
- token env는 서비스별로 분리한다.
- local mode를 포함한 모든 실행 모드에서 token 누락과 빈 값을 허용하지 않는다.
- token 미설정은 503, token 누락 또는 불일치는 401로 차단한다.
- local 예시는 `.env`에만 채우고, repository에는 실제 secret을 커밋하지 않는다.

| Service | Base URL env | Token env | Header env |
| --- | --- | --- | --- |
| notification-service | `NOTIFICATION_SERVICE_BASE_URL` | `NOTIFICATION_INTERNAL_API_TOKEN` | `NOTIFICATION_INTERNAL_API_TOKEN_HEADER` |
| reporting-service | `REPORTING_SERVICE_BASE_URL` | `REPORTING_INTERNAL_API_TOKEN` | `REPORTING_INTERNAL_API_TOKEN_HEADER` |
| payment-service | `PAYMENT_SERVICE_BASE_URL` | `PAYMENT_INTERNAL_API_TOKEN` | `PAYMENT_INTERNAL_API_TOKEN_HEADER` |
| reservation-service | `RESERVATION_SERVICE_BASE_URL` | `RESERVATION_INTERNAL_API_TOKEN` | `RESERVATION_INTERNAL_API_TOKEN_HEADER` |
| ticket-service | `TICKET_SERVICE_BASE_URL` | `TICKET_INTERNAL_API_TOKEN` | `TICKET_INTERNAL_API_TOKEN_HEADER` |

## Docker Compose Contract

- `docker-compose.yml`은 gateway, backend, frontend, PostgreSQL, Redis, 그리고 5개 MSA service를 포함한다.
- MSA service는 `com.ticketwar.msa-ready=true` label을 가진다.
- gateway는 기본적으로 `127.0.0.1:${GATEWAY_PORT}:8080`에 bind한다.
- service dependency는 `condition: service_healthy`를 기준으로 한다.
- shared DB mode에서는 하나의 PostgreSQL을 사용하되, ownership/preflight가 직접 접근 debt를 추적한다.
- schema-separated mode는 다음 단계에서 service schema, service DB user, service별 Flyway migration으로 전환한다.

## CI/Preflight Contract

- `MSA Service Quality`는 5개 MSA service의 `spotlessCheck test`를 matrix로 실행한다.
- `MSA Docker Build`는 5개 MSA service의 Dockerfile build를 matrix로 검증한다.
- `contract-check`는 API DTO, MSA service quality, operational readiness, shared DB ownership, schema boundary, direct DB JOIN debt, ops/security/CI finalization 계약을 확인한다.
- `Release Candidate Readiness Check`는 release 전 필수 문서와 스크립트를 검증하고, MSA 관련 preflight를 한 번에 실행한다.
- 실패 메시지는 어떤 문서, env, route, script가 빠졌는지 바로 알 수 있어야 한다.

## Rollback and Failure Policy

- feature flag rollback 순서는 `ticket -> reservation -> payment` 순서를 기본으로 한다.
- gateway route rollback은 사용자-facing route를 backend path로 유지하고, public internal route를 닫는 방향을 우선한다.
- gateway는 요청에 `X-Trace-Id`가 없으면 gateway request id를 fallback trace id로 전달한다.
- internal service timeout은 `INTERNAL_SERVICE_CONNECT_TIMEOUT=2s`, `INTERNAL_SERVICE_READ_TIMEOUT=5s`를 기본값으로 둔다.
- 상태 전이 요청은 무리한 retry보다 멱등키, outbox, inbox, 수동 복구 기준을 우선한다.
- shared DB mode에서는 destructive migration을 금지하고, schema 변경은 rollback 가능한 방식으로 작성한다.

## MSA v2 Follow-up

- service별 schema/DB user 분리
- broker 기반 outbox relay
- service별 consumer inbox와 DLQ 운영 도구
- gateway production ingress에서 `/internal/**` 차단 적용
- OpenTelemetry 기반 trace 전파와 metric dashboard

## Verification

- gateway 운영 독립성 검사: `powershell -ExecutionPolicy Bypass -File scripts/msa/check-gateway-operational-independence.ps1`
- 빠른 최종 계약 검사: `powershell -ExecutionPolicy Bypass -File scripts/msa/check-msa-ops-security-ci-finalization.ps1`
- 릴리즈 후보 검사: `powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1`
