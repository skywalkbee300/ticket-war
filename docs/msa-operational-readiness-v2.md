# MSA Operational Readiness v2

이 문서는 현재 분리된 `notification-service`, `reporting-service`, `payment-service`, `reservation-service`, `ticket-service`를 운영 전환 가능한 형태로 다루기 위한 최소 기준이다. 아직 완전한 DB 물리 분리는 아니므로, 이 문서의 목표는 "서비스를 더 쪼개기"보다 "이미 분리한 서비스를 안전하게 라우팅, 추적, 검증, 롤백할 수 있게 만들기"다.

## Gateway Route Profiles

**local mode**

- 대상: 로컬 개발과 PR smoke 검증
- gateway bind: `GATEWAY_BIND_ADDRESS=127.0.0.1`
- `/api/**`, `/ws/**`는 backend로 보낸다.
- `/internal/notifications/**`, `/internal/reports/**`, `/internal/payments/**`, `/internal/reservations/**`, `/internal/tickets/**`는 로컬 편의를 위해 gateway에 존재할 수 있다.
- local mode에서는 개발 편의를 위해 internal token을 비워둘 수 있다.
- token을 설정한 경우에는 local mode에서도 각 서비스의 `X-Internal-Service-Token` 검증을 통과해야 한다.

**msa-dev mode**

- 대상: 통합 개발 환경
- gateway는 사용자-facing API와 WebSocket을 우선 담당한다.
- service-to-service 호출은 가능하면 compose network 또는 private network DNS를 사용한다.
- `/internal/**`는 public ingress에서 직접 노출하지 않는다.
- backend feature flag `MSA_PAYMENT_ENABLED`, `MSA_RESERVATION_ENABLED`, `MSA_TICKET_ENABLED`로 런타임 책임 이관 범위를 제어한다.

**production-like mode**

- 대상: 운영 전 rehearsal
- public gateway는 `/api/**`, `/ws/**`, frontend 정적 파일만 노출한다.
- `/internal/**`는 private network 또는 service mesh 내부에서만 접근 가능해야 한다.
- `gateway/nginx.public.conf`는 public ingress에서 `/internal`과 `/internal/**`를 `404`로 차단하는 기준 config다.
- `docker-compose.gateway-public.yml`은 internal service의 host port publish를 `ports: !reset []`로 제거한다.
- internal API token은 서비스별로 분리한다.
- 변경은 backend flag off -> service deploy -> smoke -> flag on -> gateway verification 순서로 진행한다.

## Internal API Exposure Policy

- `/internal/**`는 사용자 브라우저가 직접 호출하는 API가 아니다.
- local mode를 제외하면 public ingress에는 `/internal/**`를 공개하지 않는다.
- token이 설정된 모든 internal service는 `InternalApiTokenFilter`로 token header를 확인한다.
- token header 기본값은 `X-Internal-Service-Token`이다.
- token은 서비스별로 분리한다.
- local mode에서는 token을 비워두면 internal endpoint 접근을 허용할 수 있다.
- msa-dev mode와 production-like mode에서는 token 누락, 빈 값, 불일치 시 서비스가 401/403 계열 응답으로 차단해야 한다.

## TraceId Policy

- 외부 요청 진입 시 backend `TraceIdFilter`가 `X-Trace-Id`를 생성하거나 전달받는다.
- backend -> service 호출 시 `X-Trace-Id`를 그대로 전달한다.
- service controller는 `X-Trace-Id`를 수신해 domain event payload 또는 audit log에 보존한다.
- event relay 또는 inbox 처리 시에도 trace id를 MDC에 복원한다.
- structured log 필드 기준은 `traceId`, `service`, `domain`, `operation`, `aggregateId`, `eventId`, `dedupeKey`, `status`다.

## Timeout, Retry, Fallback Policy

- backend internal service client는 기본 timeout을 사용한다.
- 기본값은 `INTERNAL_SERVICE_CONNECT_TIMEOUT=2s`, `INTERNAL_SERVICE_READ_TIMEOUT=5s`다.
- 조회성 요청은 timeout 시 사용자에게 재시도 가능한 오류로 변환한다.
- 결제/예약/티켓 상태 전이 요청은 retry보다 멱등키와 event/outbox 재처리를 우선한다.
- fallback은 핵심 흐름을 깨지 않는 범위에서만 사용한다.
- payment/reservation/ticket 런타임 이관 flag가 off이면 기존 monolith path를 유지한다.
- flag on 상태에서 service 호출 실패가 발생하면 traceId와 operation을 남기고 수동 복구 가능한 실패로 남겨야 한다.

## CI and Docker Image Build Policy

- 서비스별 품질 게이트는 `MSA Service Quality` matrix로 유지한다.
- 대상 서비스는 `notification-service`, `reporting-service`, `payment-service`, `reservation-service`, `ticket-service`다.
- 각 서비스는 `spotlessCheck test`를 통과해야 한다.
- 각 서비스는 독립 Dockerfile을 가진다.
- Docker image build는 release 후보 또는 배포 workflow에서 서비스별로 검증한다.
- changed path 기반 선택 빌드는 가능하지만, 공통 contract 변경 시 모든 MSA service quality를 다시 실행해야 한다.

## Deployment Order

1. DB migration 적용
2. notification/reporting 같은 side-effect service 배포
3. payment/reservation/ticket service 배포
4. backend 배포, feature flag는 기본 off 유지
5. service healthcheck와 internal token smoke 검증
6. backend feature flag를 payment -> reservation -> ticket 순서로 켠다.
7. gateway route와 frontend API base URL smoke를 확인한다.
8. 결제 성공 -> 예약 확정 -> 티켓 발급 -> 알림/리포트 반영을 traceId로 확인한다.

## Rollback Policy

- 장애가 backend facade 이전이면 gateway를 기존 backend path로 유지한다.
- 장애가 service 호출 이후라면 해당 feature flag를 off로 되돌린다.
- 실패한 event/outbox/inbox record는 삭제하지 않고 재처리 또는 수동 복구 대상으로 남긴다.
- shared DB mode에서는 schema 변경 rollback이 어렵기 때문에 destructive migration은 금지한다.
- 장애 분석 기준은 traceId, eventId, dedupeKey, aggregateId다.

## Shared DB Limitation

- 현재 MSA v2는 서비스 프로세스와 runtime responsibility를 분리했지만 shared DB를 사용한다.
- shared DB는 1차 운영 전환 비용을 줄이지만, 진짜 독립 배포와 장애 격리에는 한계가 있다.
- 다음 단계는 service schema 분리, service별 Flyway migration 분리, shared DB direct access allowlist 축소다.
- 최종 단계는 DB 물리 분리와 broker 기반 event relay다.

## Verification

- gateway 운영 독립성 검사: `powershell -ExecutionPolicy Bypass -File scripts/msa/check-gateway-operational-independence.ps1`
- 빠른 계약 검사: `powershell -ExecutionPolicy Bypass -File scripts/msa/check-msa-operational-readiness.ps1`
- 운영/보안/CI 최종 계약 검사: `powershell -ExecutionPolicy Bypass -File scripts/msa/check-msa-ops-security-ci-finalization.ps1`
- 릴리즈 후보 검사: `powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1`
- 전체 품질 검사: `powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1 -RunFullQuality`
