# MSA 전환 전 릴리즈 안정화 패키지 v1

## 목적

지금 코드베이스는 예매, 좌석, 결제, 티켓, 알림, 정산, 관리자 운영 기능이 대부분 모놀리스 안에 들어와 있다.

MSA로 바로 분리하기 전에 먼저 현재 모놀리스를 릴리즈 후보 수준으로 안정화한다. 이 문서는 수동 QA, 자동 preflight, 대량 좌석 데이터 성능 점검, API 계약, 도메인 경계, MSA 분리 우선순위를 한 곳에서 추적하기 위한 기준 문서다.

## 원칙

- 기능 추가보다 회귀 방어를 우선한다.
- 서비스 분리보다 계약 고정을 우선한다.
- 실제 인프라 작업은 하지 않고, 코드/문서/자동 점검으로 확인 가능한 범위만 다룬다.
- 예약/좌석/결제처럼 동시성과 정합성이 큰 도메인은 마지막에 분리한다.
- 알림/리포팅처럼 비동기와 read model 성격이 강한 도메인부터 분리 후보로 본다.

## 릴리즈 후보 QA

**사용자 플로우**

- 비로그인 사용자가 경기 목록을 조회할 수 있는지 확인한다.
- 로그인 사용자가 좌석 선택 새 창에 진입할 수 있는지 확인한다.
- 대기열 입장 세션이 새로고침 후에도 남은 시간 기준으로 유지되는지 확인한다.
- 좌석 선택 가능 시간이 만료되면 좌석 선택 화면이 차단되는지 확인한다.
- 좌석을 선택한 뒤 결제 단계로 이동할 때만 Hold가 확정되는지 확인한다.
- 결제 단계 뒤로가기 또는 이탈 시 pending hold가 해제되는지 확인한다.
- 결제 성공/실패/취소 콜백 후 사용자 안내와 내 예매/내 티켓 상태가 일관되는지 확인한다.
- 티켓 QR, 종이 수령, 취소, 검표 완료 상태별 UI가 정책에 맞는지 확인한다.
- 환불/취소 후 좌석 상태와 취소표 offer 흐름이 어긋나지 않는지 확인한다.

**관리자 플로우**

- `SUPER_ADMIN`이 관리자 권한, 경기, 좌석, 가격, 공지, 정산 화면에 접근할 수 있는지 확인한다.
- `GAME_ADMIN`, `SEAT_ADMIN`, `POLICY_ADMIN`, `PAYMENT_ADMIN`, `GATE_ADMIN`, `BOX_OFFICE_ADMIN`, `AUDITOR` 권한별 접근 제한을 확인한다.
- 경기 생성/수정, 좌석 템플릿 적용, 가격 정책 변경, 공지 게시가 감사로그를 남기는지 확인한다.
- 단체/현장/특수 예매 채널이 좌석 상태와 티켓 발급 정책을 깨지 않는지 확인한다.
- 정산 마감 전 결제/환불 대사 결과가 확인되는지 확인한다.

## 대량 좌석 성능 점검

9개 가상 구장 seed는 MSA 전 성능 점검의 기본 데이터셋이다.

**확인 기준**

- 경기 목록 조회가 비로그인 상태에서도 정상 응답한다.
- 구장당 약 4천 석 규모에서 좌석 구역 목록이 빠르게 표시된다.
- 좌석 선택 화면은 전체 좌석을 한 번에 디버깅 UI처럼 노출하지 않고, 구역 선택 후 좌석을 보여준다.
- `seats(game_id, status)` 기존 인덱스가 대량 좌석 조회에 충분한지 확인한다.
- 필요 시 `seats(game_id, section, status)` 인덱스 후보를 별도 이슈로 분리한다.
- `reservations(game_id, status)`, `payments(payment_request_id)`, `tickets(ticket_number)` 조회가 병목이 되지 않는지 확인한다.
- Redis 입장 세션, queue token, checkout session, hold TTL이 만료 후 남지 않는지 확인한다.

**자동 점검**

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-virtual-stadium-seat-seed.ps1
```

이 스크립트는 9개 가상 템플릿, 13개 좌석 구역, 동적 경기일, 대량 좌석 생성 규칙이 migration에 남아 있는지 확인한다.

**쿼리 플랜 점검**

```powershell
psql "$env:DATABASE_URL" -f scripts/release-candidate/seat-query-performance-review.sql
```

확인 포인트:

- 좌석 구역/상태 집계가 `seats(game_id, status)` 또는 더 적절한 복합 인덱스를 타는지 확인한다.
- 특정 구역 좌석 목록 조회가 `game_id + section` 조건에서 과도한 sequential scan을 만들지 않는지 확인한다.
- 활성 예약 조회가 `idx_reservations_game_status_user` 또는 유사 인덱스를 타는지 확인한다.
- 결제/환불 조회가 status/responded_at 정렬에서 병목이 되지 않는지 확인한다.
- 실제 인덱스 추가가 필요하면 `chore: 좌석/예매 조회 인덱스 튜닝 v1` 같은 별도 migration 이슈로 분리한다.

## API 계약 정리

MSA 분리 전에는 API와 이벤트 계약이 먼저 고정되어야 한다.

**REST/API 계약**

- Reservation API는 좌석 선택, batch hold, release, checkout entry 계약을 고정한다.
- Payment API는 checkout prepare/complete, provider callback, refund, reconciliation 계약을 고정한다.
- Ticket API는 내 티켓, QR, 검표, 선물, 수령 방식 계약을 고정한다.
- Notification API는 알림 목록, 수신 설정, 실패 알림 재시도 계약을 고정한다.
- Reporting API는 운영 리포트, 정산 마감, PG 대사 계약을 고정한다.
- 프론트 타입과 백엔드 DTO drift는 `docs/api-contract-map.json`과 `scripts/spec/check-api-dto-sync.ps1`로 최소 점검한다.

**이벤트 계약**

- 이벤트 공통 envelope는 `docs/msa-readiness-v1.md`와 `docs/msa-event-contracts-v1.json`을 기준으로 한다.
- 이벤트는 최소 `eventId`, `eventType`, `eventVersion`, `occurredAt`, `producer`, `aggregateType`, `aggregateId`, `dedupeKey`, `traceId`, `payload`를 가진다.
- `payment.succeeded.v1`, `payment.failed.v1`, `ticket.issued.v1`, `payment.refund.completed.v1`, `game.changed.v1`, `resale.offer.issued.v1`, `notification.send.requested.v1`는 MSA 전환 전 필수 이벤트 후보로 유지한다.

## 도메인 경계

| 도메인 | MSA 전 책임 | 분리 전 확인할 것 |
| --- | --- | --- |
| Reservation | 좌석 선택, 입장 세션, Hold, 예약 상태 전이 | Redis hold와 DB reservation 보정, 좌석 상태 이벤트 after-commit |
| Payment | 결제, 환불, PG callback/webhook, 대사 | 멱등성, provider status normalize, Ticket/Notification 직접 호출 제거 후보 |
| Ticket | 발권, QR, 검표, 선물, 수령 방식 | Payment 성공/환불 이벤트 기반 전환 가능성 |
| Notification | 알림 저장, 이메일/SMS 발송, 실패 재시도 | 첫 분리 후보. outbox/dedupe key와 실패 재시도 정책 |
| Pricing/Membership | 가격, 권종, 쿠폰, 선예매/멤버십 자격 | 결제 시점 가격 snapshot과 access grant 기준 |
| Reporting | 정산, 리포트, PG/환불 대사 | `ReportingReadPort` 기반 read snapshot 경계 유지, settlement aggregate 소유권 재검토 |
| Game/Seat | 경기/좌석 마스터, 좌석 템플릿, 운영 상태 | 대량 좌석 조회 성능과 좌석 템플릿 관리 경계 |
| Sales Channel | 단체/현장/특수 예매 | 운영자 개입 판매와 일반 예매의 좌석 상태 충돌 방지 |

## 직접 호출 축소 후보

| 현재 흐름 | 위험 | 전환 후보 |
| --- | --- | --- |
| 결제 성공 후 티켓 발급 직접 호출 | Payment 분리 시 Ticket 트랜잭션과 강결합 | `payment.succeeded.v1` 이벤트 |
| 환불 완료 후 티켓 취소/취소표 offer/알림 직접 호출 | 환불 장애가 여러 도메인으로 전파 | `payment.refund.completed.v1` 이벤트 |
| 티켓 발급 후 알림 outbox 저장 | 알림 장애가 발권 흐름을 방해하지 않도록 비동기화 필요 | `notification.send.requested.v1` 외부 consumer 전환 |
| 경기 취소/연기 후 알림/환불/리포트 직접 반영 | 순서 역전과 재처리 어려움 | `game.changed.v1` 이벤트 |
| 운영 리포트가 원장 테이블 직접 집계 | Reporting 분리 시 DB 공유 위험 | `ReportingReadPort` 또는 projection read model |

## 도메인 직접 의존 기준선

MSA 전환 전에는 새 기능을 붙일 때 도메인 간 직접 import가 조용히 늘어나는 것을 막아야 한다.

현재 기준선은 `docs/msa-domain-dependency-baseline.json`에 저장한다. 이 기준선은 backend core domain 사이의 직접 import edge, 파일 수, import 사용 수를 기록한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-domain-dependency-baseline.ps1
```

새 직접 의존이 늘어나면 먼저 아래를 검토한다.

- 같은 모듈 안에 둘 책임인지 확인한다.
- port/interface로 의존 방향을 뒤집을 수 있는지 확인한다.
- 도메인 이벤트로 후속 처리를 분리할 수 있는지 확인한다.
- 조회 전용이면 projection/read model로 빼는 편이 나은지 확인한다.

정말 필요한 직접 의존이면 `docs/msa-readiness-v1.md`에 사유를 남긴 뒤 아래 명령으로 기준선을 갱신한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-domain-dependency-baseline.ps1 -UpdateBaseline
```

## 시간 의존성 기준선

MSA 전환 전에는 만료, 오픈/마감, 환불 deadline, 토큰 TTL처럼 시간 의존 로직이 테스트에서 재현 가능해야 한다.

신규 서비스 코드는 `OffsetDateTime.now()` 같은 직접 호출보다 `java.time.Clock` 주입을 우선한다. 현재 남아 있는 직접 시간 호출 기준선은 `docs/time-dependency-baseline.json`에 저장한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-time-dependency-baseline.ps1
```

새 직접 시간 호출이 감지되면 아래 순서로 검토한다.

- 서비스/컴포넌트에 `Clock`을 주입할 수 있는지 확인한다.
- 엔티티 내부 상태 전이처럼 당장 바꾸기 어려운 경우 서비스 메서드에서 시간 값을 받아 넘길 수 있는지 확인한다.
- 테스트 fixture에서 현재 시각에 의존하지 않도록 고정 Clock을 사용할 수 있는지 확인한다.
- 의도적으로 직접 호출을 남기는 경우에만 기준선을 갱신한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-time-dependency-baseline.ps1 -UpdateBaseline
```

## MSA 분리 우선순위

**1순위: Notification**

- 장애 격리 효과가 크고 핵심 예매 트랜잭션과 분리하기 쉽다.
- 알림 outbox, dedupe key, 실패 재시도 운영 흐름이 이미 존재한다.
- 첫 분리 시 이벤트 소비자와 발송 worker부터 떼어내는 것이 현실적이다.
- 현재 `notification_request_outbox`와 내부 scheduler로 `notification.send.requested.v1` 저장/처리 경계를 만들었다.

**2순위: Reporting**

- read model 성격이 강하다.
- 원장 데이터를 수정하지 않으므로 장애 격리가 쉽다.
- 결제/티켓/예약 이벤트 projection으로 전환할 수 있다.

**3순위: Payment**

- PG callback, webhook, refund, reconciliation은 독립성이 높다.
- 다만 Ticket/Reservation 후속 처리를 이벤트로 바꾸기 전에는 분리하지 않는다.

**4순위: Ticket**

- QR/검표/선물/수령 방식은 분리 가치가 있다.
- Payment 성공/환불 이벤트 기반 발권/취소가 먼저 안정화되어야 한다.

**5순위: Reservation**

- 좌석, Redis, 대기열, 결제 진입이 모두 얽힌 핵심 도메인이다.
- 가장 나중에 분리한다.
- MSA 전환 전에는 모놀리스 내부에서 port/interface를 먼저 정리한다.

## 자동 preflight

릴리즈 후보 기준과 MSA 준비 기준은 아래 명령으로 확인한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1
```

로컬 백엔드까지 떠 있다면 smoke check를 함께 실행한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1 -RunSmoke
```

품질 게이트까지 한 번에 보려면 아래 명령을 사용한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1 -RunFullQuality
```

## 완료 기준

- [ ] 릴리즈 후보 QA 체크리스트가 문서화되어 있다.
- [ ] 9개 가상 구장 대량 좌석 seed가 자동 점검 대상에 포함되어 있다.
- [ ] API DTO sync check가 통과한다.
- [ ] MSA readiness check가 통과한다.
- [ ] 도메인 경계와 데이터 소유권 기준이 유지된다.
- [ ] 이벤트 계약 초안과 outbox/dedupe key 기준이 유지된다.
- [ ] 도메인 직접 의존 기준선이 유지된다.
- [ ] 시간 의존성 기준선이 유지된다.
- [ ] MSA 분리 우선순위가 명확하다.
- [ ] Notification/Reporting부터 분리해야 한다는 판단 근거가 문서화되어 있다.
