# MSA 로컬 실행 / Docker Compose 정리 v1

이 문서는 `ticket-war`를 MSA로 실제 분리하기 전에 로컬 실행 기준을 정리하기 위한 문서다.
현재 기본 실행 단위는 단일 Spring Boot backend, Notification, Reporting, Payment, Reservation, Ticket 독립 서비스의 혼합 모드다.
Reservation/Ticket은 첫 단계에서 기존 backend와 같은 PostgreSQL schema를 공유하면서 internal API와 domain event outbox 계약을 제공한다.

## 목표

- 단일 backend 실행 모드와 분리 서비스 실행 모드를 명확히 구분한다.
- PostgreSQL, Redis 같은 공통 인프라를 먼저 안정적으로 띄울 수 있게 한다.
- 서비스별 포트, base URL, env 이름 규칙을 미리 고정한다.
- Docker Desktop이 없어도 CI/preflight에서 문서와 compose 계약을 정적으로 검증한다.
- Docker가 있으면 `docker compose config`와 실행 상태까지 확인할 수 있게 한다.
- 로컬 Gateway를 통해 frontend, backend, internal service API를 한 진입점으로 묶는다.

## 현재 실행 모드

**단일 backend 실행 모드**

- 기본 개발 모드다.
- `backend` 컨테이너 하나가 Reservation, Payment, Ticket과 기존 호환 API를 포함한다.
- `postgres`, `redis`는 공통 인프라 컨테이너로 실행한다.
- `frontend`는 Nginx 정적 서빙 컨테이너로 실행하거나, 로컬에서 `npm run dev`로 직접 실행한다.

**인프라 only 모드**

- DB/Redis만 Docker로 띄우고 backend/frontend는 IDE 또는 터미널에서 직접 실행한다.
- 백엔드 직접 실행 시 `backend/.env`는 `DB_HOST=localhost`, `REDIS_HOST=localhost`를 사용한다.
- Compose 실행 시 `compose.local.env`는 `DB_HOST=postgres`, `REDIS_HOST=redis`를 사용한다.

**분리 서비스 실행 모드**

- Notification은 `notification-service` 컨테이너로 분리되어 outbox 소비/발송/재시도를 담당한다.
- backend는 Notification 요청 outbox를 생성하고, compose 실행 시 backend local notification processor는 기본적으로 비활성화한다.
- `notification-service`의 `/internal/**` 운영 API는 `NOTIFICATION_INTERNAL_API_TOKEN`이 설정된 경우 `X-Internal-Service-Token` 헤더로 보호한다.
- `notification-service`는 `PROCESSING` 상태로 멈춘 outbox를 `NOTIFICATION_REQUEST_OUTBOX_PROCESSING_TIMEOUT_SECONDS` 이후 재처리 대상으로 본다.
- Reporting은 `reporting-service` 컨테이너로 분리되어 운영 리포트/정산/PG 대사 internal API를 제공한다.
- `reporting-service`의 `/internal/**` 운영 API는 `REPORTING_INTERNAL_API_TOKEN`이 설정된 경우 `X-Internal-Service-Token` 헤더로 보호한다.
- Reporting은 첫 단계에서 기존 PostgreSQL schema를 공유해 read model과 정산 상태를 처리한다.
- Payment는 `payment-service` 컨테이너로 분리되어 결제 상태 전이, 웹훅 멱등성 ledger, 결제 도메인 이벤트 outbox 발행 internal API를 제공한다.
- `payment-service`의 `/internal/**` 운영 API는 `PAYMENT_INTERNAL_API_TOKEN`이 설정된 경우 `X-Internal-Service-Token` 헤더로 보호한다.
- Payment는 첫 단계에서 기존 PostgreSQL schema를 공유해 `payments`, `payment_domain_event_outbox`, `payment_service_webhook_events`를 처리한다.
- Reservation은 `reservation-service` 컨테이너로 분리되어 예약 상태 전이, 좌석 상태 보정, 예약 도메인 이벤트 outbox 발행 internal API를 제공한다.
- `reservation-service`의 `/internal/**` 운영 API는 `RESERVATION_INTERNAL_API_TOKEN`이 설정된 경우 `X-Internal-Service-Token` 헤더로 보호한다.
- Ticket은 `ticket-service` 컨테이너로 분리되어 티켓 발급, 취소, 검표 상태 전이, 티켓 도메인 이벤트 outbox 발행 internal API를 제공한다.
- `ticket-service`의 `/internal/**` 운영 API는 `TICKET_INTERNAL_API_TOKEN`이 설정된 경우 `X-Internal-Service-Token` 헤더로 보호한다.

## Compose 파일 역할

- `docker-compose.yml`: 공통 실행 정의, 이미지 실행, 공통 인프라, 헬스체크, 네트워크, 포트 env 계약
- `docker-compose.local.yml`: 로컬 소스 빌드 오버레이
- `compose.local.env.example`: 로컬 Docker 실행용 env 템플릿
- `compose.ecr.env.example`: 원격 이미지 + 로컬 인프라 실행용 env 템플릿

현재 Compose는 Notification, Reporting, Payment, Reservation, Ticket 독립 서비스 컨테이너를 포함한다.
또한 `gateway` 컨테이너는 Nginx 기반 로컬 단일 진입점으로 동작한다.

## 로컬 실행 명령

**전체 로컬 스택**

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

**인프라만 실행**

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml up -d postgres redis
```

**Compose config 검증**

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml config --quiet
```

**MSA 로컬 실행 계약 검증**

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1
```

개인 `compose.local.env`가 example 대비 빠진 키를 보고 싶다면 다음 옵션을 사용한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -ShowDriftWarnings
```

**컨테이너 실행 상태까지 검증**

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -CheckRunning
```

`-CheckRunning`은 Docker Desktop과 실행 중인 compose stack이 필요하다.
CI나 일반 preflight에서는 Docker가 없어도 정적 계약 검증만 통과할 수 있게 한다.

## 서비스 포트 / URL 계약

| 경계 | 현재 상태 | 로컬 포트 계약 | 내부 base URL 계약 |
| --- | --- | --- | --- |
| Frontend | 컨테이너 또는 Vite 직접 실행 | `FRONTEND_PORT=5173` | `http://localhost:5173` |
| Gateway | 로컬 단일 진입점 | `GATEWAY_BIND_ADDRESS=127.0.0.1`, `GATEWAY_PORT=18080` | `http://gateway:8080` |
| Backend monolith | 현재 기본 API | `BACKEND_PORT=8080` | `http://backend:8080` |
| PostgreSQL | 공통 인프라 | `POSTGRES_PORT=5432` | `postgres:5432` |
| Redis | 공통 인프라 | `REDIS_PUBLISHED_PORT=6379` | `redis:6379` |
| Notification | 독립 서비스 시작 | `NOTIFICATION_SERVICE_PORT=18081` | `NOTIFICATION_SERVICE_BASE_URL=http://notification-service:18081` |
| Reporting | 독립 서비스 시작 | `REPORTING_SERVICE_PORT=18082` | `REPORTING_SERVICE_BASE_URL=http://reporting-service:18082` |
| Payment | 독립 서비스 시작 | `PAYMENT_SERVICE_PORT=18083` | `PAYMENT_SERVICE_BASE_URL=http://payment-service:18083` |
| Reservation | 독립 서비스 시작 | `RESERVATION_SERVICE_PORT=18084` | `RESERVATION_SERVICE_BASE_URL=http://reservation-service:18084` |
| Ticket | 독립 서비스 시작 | `TICKET_SERVICE_PORT=18085` | `TICKET_SERVICE_BASE_URL=http://ticket-service:18085` |

Backend 컨테이너 내부 포트는 `8080`으로 고정한다.
로컬 PC에서 노출되는 포트만 `BACKEND_PORT`로 변경한다.
예를 들어 `BACKEND_PORT=18088`이면 호스트에서는 `http://localhost:18088`으로 접근하지만, 컨테이너 내부 healthcheck와 서비스 간 통신 기준은 계속 `8080`이다.

Gateway는 기본적으로 `http://localhost:18080`에 노출된다.
Compose 기본값은 `127.0.0.1:18080`으로 바인딩하므로 로컬 PC 밖에서는 접근할 수 없다.
내부 운영 API route도 gateway에 포함되기 때문에 로컬 외 환경에서 gateway를 외부 네트워크에 바인딩하지 않는다.
브라우저는 gateway를 통해 frontend를 열 수 있고, API/WebSocket/internal route는 다음 기준으로 proxy된다.

| Gateway route | 대상 |
| --- | --- |
| `/` | `frontend:80` |
| `/api/**` | `backend:8080` |
| `/ws/**` | `backend:8080` |
| `/internal/notifications/**` | `notification-service:18081` |
| `/internal/reports/**` | `reporting-service:18082` |
| `/internal/payments/**` | `payment-service:18083` |
| `/internal/reservations/**` | `reservation-service:18084` |
| `/internal/tickets/**` | `ticket-service:18085` |

## 환경 변수 네이밍 규칙

- 외부 공개 포트는 `{SERVICE}_PORT` 또는 `{INFRA}_PUBLISHED_PORT` 형식으로 둔다.
- 컨테이너 내부 포트는 서비스 코드 기본값을 우선한다.
- 서비스 간 호출 URL은 `{DOMAIN}_SERVICE_BASE_URL` 형식으로 둔다.
- Redis TLS 여부는 `REDIS_SSL_ENABLED`로 통일한다.
- secret 값은 example에서는 `change-this-*` 또는 `change-me-*`만 사용한다.
- 독립 서비스의 내부 운영 API 토큰은 `{SERVICE}_INTERNAL_API_TOKEN` 형식을 사용한다. 로컬 개발에서는 비워둘 수 있지만, 원격 이미지/운영 유사 실행에서는 반드시 값을 설정한다.
- gateway를 통해 브라우저를 열려면 `VITE_API_BASE_URL=http://localhost:18080`, `VITE_WS_BASE_URL=ws://localhost:18080/ws`를 사용한다.
- gateway를 로컬 외 네트워크에 열어야 하는 특별한 검증이 아니라면 `GATEWAY_BIND_ADDRESS=127.0.0.1`을 유지한다.

## 헬스체크 기준

- `postgres`: `pg_isready`
- `redis`: `redis-cli ping`
- `backend`: `/api/v1/health`
- `notification-service`: `/api/v1/health`
- `reporting-service`: `/api/v1/health`
- `payment-service`: `/api/v1/health`
- `reservation-service`: `/api/v1/health`
- `ticket-service`: `/api/v1/health`
- `frontend`: `/`
- `gateway`: `/health`

`frontend`는 `backend`, `notification-service`, `reporting-service`, `payment-service`, `reservation-service`, `ticket-service`의 `service_healthy` 이후 시작한다.
`gateway`는 frontend와 모든 backend-side 서비스의 `service_healthy` 이후 시작한다.
이 기준은 나중에 분리 서비스가 생겨도 그대로 확장한다.

## 분리 서비스 추가 시 권장 방식

1. 새 서비스 Dockerfile 또는 모듈을 만든다.
2. `docker-compose.msa.yml` 같은 override 파일에 새 서비스를 추가한다.
3. 새 서비스에 `com.ticketwar.boundary` label을 붙인다.
4. 새 서비스의 healthcheck를 추가한다.
5. `compose.local.env.example`에 포트와 base URL을 추가한다.
6. `scripts/msa-local/check-compose-local.ps1`의 필수 키/문서 검증을 갱신한다.
7. 단일 backend와 분리 서비스가 동시에 같은 책임을 수행하지 않도록 profile 또는 feature flag를 둔다.
8. 외부 노출이 필요한 route라면 `gateway/nginx.conf`와 서비스별 CI matrix를 함께 갱신한다.

## 주의할 점

- Notification은 독립 서비스로 분리되었지만, 첫 단계에서는 기존 PostgreSQL schema를 함께 읽는 전환 구조다.
- Reporting은 독립 서비스로 분리되었지만, 첫 단계에서는 기존 PostgreSQL schema를 함께 읽고 `game_settlements`와 `admin_audit_logs`에 제한적으로 기록하는 전환 구조다.
- Payment는 독립 서비스로 분리되었지만, 첫 단계에서는 기존 PostgreSQL schema를 함께 읽고 `payments` 상태 전이와 outbox 기록을 처리하는 전환 구조다.
- Reservation은 독립 서비스로 분리되었지만, 첫 단계에서는 기존 PostgreSQL schema를 함께 읽고 `reservations`, `seats`, `reservation_domain_event_outbox`를 처리하는 전환 구조다.
- Ticket은 독립 서비스로 분리되었지만, 첫 단계에서는 기존 PostgreSQL schema를 함께 읽고 `tickets`, `ticket_domain_event_outbox`를 처리하는 전환 구조다.
- 완전한 MSA가 되려면 후속 이슈에서 Notification 전용 DB/schema와 서비스 간 API/event 계약을 더 분리해야 한다.
- Shared DB 접근 기준은 `docs/msa-db-ownership-v1.md`와 `scripts/msa/check-shared-db-ownership.ps1`로 관리한다.
- 서비스별 품질 게이트 기준은 `scripts/msa/check-msa-service-quality.ps1`와 CI matrix로 관리한다.
- `NOTIFICATION_INTERNAL_API_TOKEN`을 비워두면 `/internal/notifications/**` 운영 API가 토큰 없이 열린다. 로컬 외 환경에서는 반드시 값을 지정해야 한다.
- `REPORTING_INTERNAL_API_TOKEN`을 비워두면 `/internal/reports/**` 운영 API가 토큰 없이 열린다. 로컬 외 환경에서는 반드시 값을 지정해야 한다.
- `PAYMENT_INTERNAL_API_TOKEN`을 비워두면 `/internal/payments/**` 운영 API가 토큰 없이 열린다. 로컬 외 환경에서는 반드시 값을 지정해야 한다.
- `RESERVATION_INTERNAL_API_TOKEN`을 비워두면 `/internal/reservations/**` 운영 API가 토큰 없이 열린다. 로컬 외 환경에서는 반드시 값을 지정해야 한다.
- `TICKET_INTERNAL_API_TOKEN`을 비워두면 `/internal/tickets/**` 운영 API가 토큰 없이 열린다. 로컬 외 환경에서는 반드시 값을 지정해야 한다.
- Docker Compose는 로컬 개발 편의를 위한 기준이며, 운영 인프라 정책을 대체하지 않는다.
- AWS/ECS/RDS/Redis 설정은 별도 인프라 작업 범위다.
- `compose.ecr.env.example`은 운영 인프라 연결용이 아니라, 원격 이미지를 로컬 PostgreSQL/Redis와 함께 실행하기 위한 템플릿이다.
- 분리 서비스가 생기기 전까지 backend monolith는 기존 기능을 그대로 제공해야 한다.
