# Reporting 독립 서비스 분리 v1

Reporting은 운영 리포트, 정산 마감, PG 대사처럼 조회 중심이고 다른 도메인의 결과를 모아 보여주는 책임이 크다.
이번 단계에서는 `reporting-service`를 별도 Spring Boot 애플리케이션으로 분리하되, DB는 기존 PostgreSQL schema를 공유한다.

## 목표

- 운영 리포트/정산/PG 대사 API를 독립 서비스에서 실행 가능하게 한다.
- backend JPA Repository 직접 의존 없이 JDBC read adapter로 리포팅 read model을 조회한다.
- 정산 상태와 감사로그 기록은 `game_settlements`, `admin_audit_logs`에 제한적으로 기록한다.
- Docker Compose에서 `reporting-service`를 healthcheck 가능한 서비스로 실행한다.

## 서비스 계약

| 항목 | 값 |
| --- | --- |
| 서비스명 | `reporting-service` |
| 기본 포트 | `18082` |
| Health | `GET /api/v1/health` (DB ping 포함) |
| Internal API base | `/internal/reports/ops` |
| 내부 토큰 헤더 | `REPORTING_INTERNAL_API_TOKEN_HEADER`, 기본 `X-Internal-Service-Token` |
| 내부 토큰 값 | `REPORTING_INTERNAL_API_TOKEN` |

`REPORTING_INTERNAL_API_TOKEN`이 비어 있으면 `/internal/**` 요청은 `503`으로 차단된다. 회전 중에는 `REPORTING_INTERNAL_API_PREVIOUS_TOKEN`에 직전 토큰을 잠시 지정할 수 있다.
로컬 외 환경에서는 반드시 토큰을 설정해야 한다.

## 제공 API

- `GET /internal/reports/ops`
  - 운영 리포트 조회
  - query: `from`, `to`, `status`
- `GET /internal/reports/ops/dashboard`
  - 운영 대시보드 요약 조회
- `GET /internal/reports/ops/settlements/{gameId}`
  - 경기별 정산 상태 조회
- `POST /internal/reports/ops/settlements/{gameId}/validate`
  - 정산 마감 전 결제 상태 검증
- `POST /internal/reports/ops/settlements/{gameId}/close`
  - 정산 마감
  - optional headers: `X-Admin-Id`, `X-Trace-Id`
- `POST /internal/reports/ops/settlements/{gameId}/reopen`
  - 정산 재오픈
  - optional headers: `X-Admin-Id`, `X-Trace-Id`
- `POST /internal/reports/ops/reconciliation`
  - PG 거래 목록과 내부 결제 내역 대사

## 현재 한계

- Reporting 전용 DB/schema 분리는 아직 하지 않는다.
- backend의 기존 관리자 리포트 API는 호환성을 위해 유지한다.
- 대기열 active/waiting 카운터는 아직 backend/Redis 소유라 `reporting-service` 대시보드에서는 0으로 응답한다.
- API Gateway/BFF 라우팅 전환은 후속 이슈에서 다룬다.

## 로컬 실행

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build reporting-service
```

전체 스택 실행 시에는 다음 명령을 사용한다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

Health 확인:

```powershell
curl http://localhost:18082/api/v1/health
```

Internal token을 설정한 경우:

```powershell
curl -H "X-Internal-Service-Token: <token>" http://localhost:18082/internal/reports/ops/dashboard
```
