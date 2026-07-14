# MSA Data, Routing, Security Operations v1

이 문서는 Kafka 운영 안정성을 담당하는 #237 이후, #239에서 서비스별 데이터 소유권과 Gateway/BFF 라우팅, internal API 보안, 배포/롤백 절차를 운영 가능한 형태로 고정한다.

## Completion Boundary

- #237: Kafka DLQ, 실패 이벤트 조회/재처리, consumer/outbox metric, 장애복구 Runbook
- #239: 서비스별 물리 DB rehearsal, 자체 Flyway, snapshot/backfill, cross-service JOIN 제거, Gateway cutover profile, token rotation, public ingress 차단
- 실제 AWS, Kubernetes, service mesh, 운영 secret 발급은 이 저장소의 범위가 아니다.

## Runtime Modes

**Shared compatibility mode**

- 기본 `docker-compose.yml`만 사용한다.
- backend와 MSA 서비스는 기존 `ticket_war.public` schema를 함께 볼 수 있다.
- 서비스 Flyway는 기본적으로 꺼져 있어 기존 backend migration이 canonical source다.

**Isolated database shadow mode**

- `docker-compose.msa-isolated.yml`을 추가한다.
- payment, reservation, ticket, notification, reporting은 각각 별도 PostgreSQL 컨테이너와 volume을 사용한다.
- 각 서비스가 자신의 `db/migration`을 실행한다.
- backend runtime flag는 기본적으로 꺼져 있다. 먼저 migration, backfill, shadow read를 검증한다.

**BFF cutover mode**

- `docker-compose.gateway-cutover.yml`을 추가한다.
- `/api/v1/admin/reports/ops/**`는 backend의 JWT/활성 계정 인증 subrequest를 통과한 뒤 reporting-service로 직접 전달한다.
- Gateway는 클라이언트가 보낸 사용자 ID/역할 헤더를 신뢰하지 않고 인증 subrequest 응답으로 덮어쓴다. reporting-service도 전달된 관리자 역할을 작업별로 다시 검사한다.
- `/api/v1/tickets`와 `/api/v1/tickets/**`는 ticket-service로 직접 전달한다. Payment의 entry,
  checkout·webhook·결과·취소·영수증·환불 조회는 payment-service로, Reservation의 Hold 생성·해제와
  batch hold는 reservation-service로 직접 전달한다. backend BFF는 인증 subrequest와 좌석 선택방
  입장 검증, 아직 조합이 필요한 관리자 경로만 유지한다.
- backend는 `MSA_PAYMENT_ENABLED`, `MSA_RESERVATION_ENABLED`, `MSA_TICKET_ENABLED`에 따라 internal service client로 command를 위임한다.
- Gateway는 reporting-service의 기존 internal API에 reporting scope token을 주입한다. 이 token은 cutover profile 시작 시 필수이며 공개 응답에 포함되지 않는다.

## Database Ownership

| 서비스 | 물리 DB | 핵심 소유 데이터 |
| --- | --- | --- |
| payment-service | `ticket_payment` | payments, webhook ledger, payment outbox |
| reservation-service | `ticket_reservation` | reservations, reservation seat inventory, reservation outbox |
| ticket-service | `ticket_ticket` | tickets, ticket outbox |
| notification-service | `ticket_notification` | notification contacts/preferences, notifications, request outbox |
| reporting-service | `ticket_reporting` | reporting read models, settlement, reporting audit |

`reservation-service`는 원본 `seats`를 JOIN하지 않고 `reservation_seat_inventory`를 사용한다. `reporting-service`는 games/payments/reservations/seats 원본을 JOIN하지 않고 `reporting_*` read model만 사용한다. ownership 단일 기준은 `docs/msa-db-ownership-map-v1.json`이다.

## Local Rehearsal

1. `compose.local.env.example`을 기준으로 로컬 env를 준비한다.
2. shared mode를 먼저 기동해 backend migration과 seed를 완료한다.
3. isolated overlay로 서비스 DB와 서비스를 기동한다.

```powershell
docker compose --env-file compose.local.env `
  -f docker-compose.yml `
  -f docker-compose.local.yml `
  -f docker-compose.msa-isolated.yml `
  up -d --build
```

4. 기존 데이터를 서비스 DB에 멱등 backfill한다.

```powershell
powershell -ExecutionPolicy Bypass `
  -File scripts/msa-db/backfill-isolated-databases.ps1
```

5. row count와 핵심 필드 digest를 비교한다.

```powershell
powershell -ExecutionPolicy Bypass `
  -File scripts/msa-db/verify-isolated-databases.ps1
```
6. reservation, ticket, payment 순으로 shadow command를 확인한다.
7. `MSA_ISOLATED_RESERVATION_ENABLED`, `MSA_ISOLATED_TICKET_ENABLED`, `MSA_ISOLATED_PAYMENT_ENABLED`을 순차적으로 켠다.

snapshot endpoint는 backend가 이미 생성한 payment/reservation row를 독립 DB에 먼저 upsert한다. 최종 상태를 stale snapshot이 되돌리지 않도록 terminal state는 덮어쓰지 않는다.

경기/좌석 관리자 변경은 `MSA_ISOLATED_REPORTING_PROJECTION_SYNC_ENABLED=true`일 때 원본 변경과 같은 트랜잭션에서 `reporting_projection_outbox`에 적재한다. 별도 worker가 reporting-service 내부 projection API로 전달하며, 실패 시 설정된 횟수와 간격으로 재시도하고 최종 실패는 `DEAD_LETTER`로 보존한다. 많은 좌석은 500석 단위로 나눈다. 좌석 projection API는 구역/등급 metadata만 바꾸며 예약 이벤트가 소유하는 좌석 상태를 덮어쓰지 않는다. worker 중단 또는 digest 불일치가 확인되면 outbox 상태를 확인한 뒤 backfill을 멱등 재실행한다.

reporting-service는 payment/reservation/ticket 이벤트만 구독한다. 티켓 발급·취소는 `reporting_tickets`에 반영하고, 지원 문의와 알림 실패 집계는 backend의 주기적 snapshot outbox로 갱신한다. 지원하지 않는 이벤트는 성공 처리하지 않고 consumer 실패/DLQ 흐름으로 보낸다.

notification 요청에는 현재 수신자의 이메일/전화번호와 snapshot 시각을 포함한다. notification-service는 dedupe 확인 후 `updated_at`이 더 최신인 연락처만 `notification_user_contacts`에 반영하므로 지연·재처리 이벤트가 최신 연락처를 되돌리지 않는다. 사용자 알림 수신 설정 변경은 독립 DB 모드에서 내부 preference projection API에도 같은 버전으로 반영되며, 동기화 실패 시 원본 변경을 롤백해 수신 거부가 유실되지 않도록 한다.

## Backfill Verification

- payment: row count와 request/reservation/금액/상태/provider/결제수단 digest
- reservation: row count와 user/game/seat/상태/채널 digest
- ticket: row count와 ticket/reservation/payment/소유자/상태 digest
- notification: contact row count와 연락처 digest, 알림 수신 설정 digest
- reporting: game/seat/payment/ticket row count와 각 projection 핵심 필드 digest
- 실패하면 source shared table을 수정하지 않는다. target volume을 폐기하고 다시 수행한다.

backfill은 destructive migration이 아니며 source table을 drop/update하지 않는다. 재실행 시 primary/unique key 기준으로 upsert한다.

## Gateway Route Cutover

운영 유사 실행은 public ingress와 BFF cutover overlay를 함께 사용한다.

```powershell
docker compose --env-file compose.local.env `
  -f docker-compose.yml `
  -f docker-compose.local.yml `
  -f docker-compose.gateway-public.yml `
  -f docker-compose.gateway-cutover.yml `
  up -d --build gateway
```

public overlay는 gateway 외 backend, frontend, Kafka, PostgreSQL, Redis, 5개 internal service의 host port를 제거한다. `/internal`과 `/internal/**`는 항상 404다.

```powershell
powershell -ExecutionPolicy Bypass `
  -File scripts/msa/smoke-gateway-cutover.ps1
```

**Rollback route profile**

1. `docker-compose.gateway-cutover.yml`을 compose 목록에서 제거한다.
2. `gateway/nginx.public.conf`로 되돌린다.
3. `MSA_PAYMENT_ENABLED=false`를 먼저 적용한다.
4. ticket, reservation flag를 차례로 끈다.
5. shared compatibility DB를 기준으로 smoke test를 수행한다.

## Internal API Security

- 서비스별 token scope는 `{SERVICE}_INTERNAL_API_TOKEN`으로 분리한다.
- 토큰이 비어 있으면 internal API는 503 fail closed다.
- 비교는 `MessageDigest.isEqual`을 사용한다.
- 회전 중에는 `{SERVICE}_INTERNAL_API_PREVIOUS_TOKEN`으로 직전 토큰을 잠시 허용한다.
- 회전 순서는 서비스에 new/current + old/previous 배포, caller를 new token으로 전환, old 사용 로그 확인, previous 제거다.
- token 값은 저장소, compose 파일, 로그, trace에 남기지 않는다.

**mTLS readiness**

- 실제 mTLS 인증서 발급과 service mesh 구성은 인프라 범위다.
- 애플리케이션은 서비스별 DNS/base URL, scope token, 단일 public ingress를 사용하므로 추후 mTLS transport로 교체 가능하다.
- mTLS 도입 후에도 application token은 authorization scope로 유지할 수 있다.

## Deployment Order

1. 서비스별 DB와 Flyway migration 실행
2. backfill 및 row/aggregate 검증
3. notification/reporting consumer shadow 실행
4. reservation-service 배포 및 snapshot/command smoke
5. ticket-service 배포 및 issue/cancel smoke
6. payment-service 배포 및 webhook idempotency smoke
7. backend feature flag 순차 전환
8. BFF cutover Gateway 적용
9. Kafka lag, failed event, outbox delay, DB connection을 관찰

## Rollback

- Gateway: cutover overlay 제거 후 public profile 복원
- Runtime: payment -> ticket -> reservation 순으로 flag off
- Database: service DB는 보존하고 shared compatibility mode로 복귀
- Migration: table/column drop 금지, forward fix 우선
- Event: #237 DLQ/수동 재처리 절차 사용
- 데이터 불일치: event replay보다 source-of-truth snapshot 재동기화를 먼저 수행

## Verification

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa/check-msa-data-routing-security-ops.ps1
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1
```

사람이 마지막으로 확인할 항목은 실제 컨테이너 기동, backfill 결과 count/checksum, Gateway 외 host port 비노출, token rotation 중 무중단 요청, feature flag rollback이다.
