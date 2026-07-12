# MSA DB Ownership Split v1

이 문서는 shared DB 호환 모드, `schema-separated mode`, 서비스별 물리 DB rehearsal의 경계를 정의한다. 기본 실행은 호환성을 유지하고, `docker-compose.msa-isolated.yml`을 추가한 경우에만 서비스별 DB와 자체 Flyway를 사용한다.

## Current Mode

- 모든 서비스는 기본적으로 `public` schema를 사용한다.
- `compose.local.env.example`의 `*_DB_SCHEMA=public` 기본값을 유지하면 기존 로컬 실행 흐름은 그대로 동작한다.
- ownership allowlist는 [msa-db-ownership-map-v1.json](./msa-db-ownership-map-v1.json)이 단일 기준이다.
- [check-shared-db-ownership.ps1](../scripts/msa/check-shared-db-ownership.ps1)는 JSON 계약의 `ownedTables`, `readTables`, `writeTables`를 기준으로 read/write 위반을 검사한다.

## Target Schema-Separated Mode

| 서비스 | 목표 schema | 목표 DB user | 쓰기 권한 |
| --- | --- | --- | --- |
| `notification-service` | `notification_schema` | `ticket_notification_user` | 알림 preferences/outbox/notification |
| `reporting-service` | `reporting_schema` | `ticket_reporting_user` | 리포트/감사/정산 projection |
| `payment-service` | `payment_schema` | `ticket_payment_user` | 결제, webhook, payment outbox |
| `reservation-service` | `reservation_schema` | `ticket_reservation_user` | 예약, reservation outbox, 전환기 seat 상태 |
| `ticket-service` | `ticket_schema` | `ticket_ticket_user` | 티켓, ticket outbox |
| event relay | `event_relay_schema` | `ticket_event_relay_user` | inbox/outbox relay ledger |

## Service Configuration

각 서비스는 다음 환경변수를 통해 schema와 계정을 바꿀 수 있다.

- `NOTIFICATION_DB_SCHEMA`, `NOTIFICATION_DB_USERNAME`, `NOTIFICATION_DB_PASSWORD`
- `REPORTING_DB_SCHEMA`, `REPORTING_DB_USERNAME`, `REPORTING_DB_PASSWORD`
- `PAYMENT_DB_SCHEMA`, `PAYMENT_DB_USERNAME`, `PAYMENT_DB_PASSWORD`
- `RESERVATION_DB_SCHEMA`, `RESERVATION_DB_USERNAME`, `RESERVATION_DB_PASSWORD`
- `TICKET_DB_SCHEMA`, `TICKET_DB_USERNAME`, `TICKET_DB_PASSWORD`

기본 shared mode에서는 Flyway가 꺼져 있다. isolated overlay에서는 서비스별 `*_DB_URL`과 `*_FLYWAY_ENABLED=true`가 주입되어 각 서비스 migration이 실행된다.

## Service별 Flyway Migration Rule

- shared compatibility mode의 canonical source는 backend migration이다.
- isolated database mode의 canonical source는 각 service `db/migration`이다.
- 기존 table 이동은 `CREATE TABLE AS`, `INSERT INTO ... SELECT`, 검증 query, rename 순서로 처리한다.
- 물리 DB가 분리되므로 각 서비스는 표준 Flyway `V{number}__*.sql` 명명 규칙을 독립적으로 사용한다.
- schema-separated mode rehearsal 전에는 `scripts/msa-db/prepare-service-schemas.sql`로 schema를 만든다.

## DB User 권한 원칙

- 쓰기 권한은 `ownedTables`와 명시된 transitional write table에만 부여한다.
- `readTables`는 read-only 권한으로 시작한다.
- Reporting은 read model 전환 전까지 읽기 범위가 넓을 수 있지만, 쓰기 권한은 reporting-owned table로 제한한다.
- Reservation의 `seats` 쓰기는 좌석 상태 전환기 예외다. 이후 seat ownership을 reservation으로 옮기거나 seat availability projection으로 대체해야 한다.

## Direct JOIN 제거 대상

| 서비스 | 제거 대상 | 대체 방식 |
| --- | --- | --- |
| `payment-service` | `reservations` JOIN | payment request 생성 시 reservation snapshot 저장 또는 reservation internal API |
| `reservation-service` | `seats` JOIN | seat availability를 reservation ownership으로 이관하거나 seat availability projection/event로 대체 |
| `ticket-service` | `payments`, `reservations` JOIN | ticket issue command에 필요한 snapshot 포함 또는 payment/reservation event payload |
| `reporting-service` | 운영 리포트 JOIN | reporting projection/read model |

직접 JOIN은 완전 금지가 아니라, 이 단계에서는 제거 대상이 명확히 보이는 상태로 둔다. 다음 이벤트/Saga 패키지에서 event payload와 projection으로 대체한다.

## Backfill Strategy

1. service schema 생성
2. owner table DDL 생성
3. `scripts/msa-db/backfill-isolated-databases.ps1`로 shared DB에서 service DB로 backfill
4. row count, 주요 aggregate id, checksum 검증
5. read-only shadow query로 결과 비교
6. service `*_DB_SCHEMA`를 service schema로 전환
7. 문제 발생 시 isolated runtime flag를 끄고 shared compatibility compose로 rollback

## Rollback Rule

- destructive migration 금지
- column drop/table drop 금지
- schema-separated rehearsal은 복사 기반으로 수행
- 실패 시 service schema를 버리고 `public` schema로 돌아간다.
- backfill 실패 row는 별도 리포트로 남기고, 원본 `public` table은 유지한다.

## Verification

- ownership 검사: `powershell -ExecutionPolicy Bypass -File scripts/msa/check-shared-db-ownership.ps1`
- schema boundary 검사: `powershell -ExecutionPolicy Bypass -File scripts/msa/check-service-schema-boundary.ps1`
- release candidate 검사: `powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1`
