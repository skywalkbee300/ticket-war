# MSA 분리 준비 패키지 v1

## 목적

지금 바로 서비스를 쪼개지는 않는다. 대신 결제, 티켓, 알림, 예매, 리포팅을 나중에 독립 서비스로 분리하기 쉽도록 도메인 경계, 데이터 소유권, 이벤트 계약, Outbox 표준, 분리 우선순위를 정리한다.

이 문서는 현재 모놀리식 코드베이스를 기준으로 작성한다. 실제 MSA 전환 전까지는 모듈 경계와 이벤트 계약의 기준 문서로 사용한다.

## 이번 이슈의 범위

**포함**

- Reservation, Payment, Ticket, Notification, Pricing, Membership, Reporting 경계 정리
- 각 도메인의 소유 데이터와 외부 참조 데이터 정리
- 주요 도메인 이벤트 계약 초안 정리
- Outbox/Event 표준 방향 정리
- 모듈 간 강한 의존 지점 식별
- 서비스 분리 우선순위와 전환 순서 정리
- 이벤트 contract test 후보와 로컬 모듈 테스트 전략 정리

**제외**

- 실제 서비스 분리
- 메시지 브로커 도입
- DB 분리
- 네트워크 API 클라이언트 구현
- 배포 파이프라인 분리

## 도메인 경계

| 도메인 | 현재 패키지 | 핵심 책임 | 소유 데이터 | 외부 참조 |
| --- | --- | --- | --- | --- |
| Reservation | `reservation` | 좌석 선점, Hold 만료, 예약 상태 전이 | `reservations`, `stadium_reservation_policies` | `games`, `seats`, pricing quote, ticket delivery method |
| Payment | `payment` | 결제 요청, 멱등성, PG 콜백, 환불/취소 보상 | `payments`, payment webhook dedupe state | reservation snapshot, ticket cancellation, resale release, notification request |
| Ticket | `ticket` | 티켓 발급, QR 검증, 검표, 선물, 수령 방식 | `tickets` | reservation snapshot, payment snapshot |
| Notification | `notification` | 사용자 알림, 이메일 발송, 실패 재시도, 수신 설정 | `user_notifications`, notification preference/email state | user id, event payload summary |
| Pricing | `pricing` | 가격 정책, 권종, 쿠폰, 선예매/접근 자격 | pricing policy, promotion, booking access grant | game/stadium/seat grade, membership eligibility |
| Membership | `membership` | 멤버십 플랜, 구독, 시즌권 포털 | membership plans/subscriptions | ticket summary, pricing access benefit |
| Reporting | `reporting` | 운영 리포트, 정산 마감, PG 대사 | `game_settlements`, reporting read models | game, seat, payment, ticket aggregates |
| Game/Seat | `game` | 경기/좌석 마스터, 좌석 템플릿, 경기 상태 | `games`, `seats`, stadium templates | reservation/payment status for operational decisions |
| Resale | `resale` | 취소표 대기, offer, offer 결제 진입 | resale waitlist/offers | game, seat, reservation, pricing, notification |
| Sales Channel | `groupbooking`, `specialbooking` | 단체/현장/초대권/시즌권 운영 발권 | group booking requests, special booking flow state | game, seat, reservation, payment, ticket |
| Governance | `bookingops`, `admin` | 오픈 캘린더, 승인, 공지, 감사로그 | approval requests, notices, audit logs | game/policy/seat/pricing target references |

## 데이터 소유권 원칙

**Reservation**

- 예약 상태의 원천은 `reservations`다.
- 좌석 상태 변경은 Reservation 유스케이스 안에서 시작될 수 있지만, 장기적으로 Seat 상태는 Game/Seat read model과 이벤트로 동기화한다.
- Payment/Ticket은 Reservation 내부 필드를 직접 수정하지 않고, 이벤트 또는 port를 통해 상태 전이를 요청해야 한다.

**Payment**

- 결제 상태의 원천은 `payments`다.
- PG 이벤트 멱등성은 Payment 도메인이 소유한다.
- 결제 성공은 `payment.succeeded.v1` 이벤트로 외부 도메인에 알린다.
- 결제 실패/미완료 보상은 `payment.failed.v1` 이벤트로 외부 도메인에 알린다.
- 환불 완료는 `payment.refund.completed.v1` 이벤트로 외부 도메인에 알린다.

**Ticket**

- 발권/검표/선물 상태의 원천은 `tickets`다.
- Ticket은 Payment 성공 이벤트를 소비해 발권하고, Payment 환불 완료 이벤트를 소비해 취소한다.
- QR nonce와 ticketNumber는 Ticket 도메인 밖으로 원문 정책을 노출하지 않는다.

**Notification**

- 알림 발송 이력과 실패/재시도 상태는 Notification 도메인이 소유한다.
- 다른 도메인은 이메일/SMS 발송 구현을 직접 호출하지 않고 `notification.send.requested.v1` 이벤트를 발행한다.
- 알림 dedupe key는 Notification 도메인이 최종 판정한다.

**Pricing**

- 가격 계산 결과는 결제/예약 시점에 snapshot으로 저장한다.
- Pricing 도메인은 quote를 제공하지만 Reservation/Payment 저장소를 직접 수정하지 않는다.
- 선예매/멤버십 자격은 Pricing 또는 Access Policy로 판단하되, Membership 원천 데이터를 참조한다.

**Membership**

- 멤버십 구독 상태의 원천은 Membership 도메인이다.
- 선예매 자격 이벤트는 Pricing/Reservation이 판단 가능한 형태로 projection 한다.
- 시즌권 포털은 Ticket 읽기 모델을 참조하지만 Ticket 상태 변경은 하지 않는다.

**Reporting**

- Reporting은 운영자 조회와 정산 마감 상태를 소유한다.
- 매출/환불/채널별 통계는 원장 데이터를 직접 수정하지 않는다.
- 장기적으로 Payment/Ticket/Reservation 이벤트를 소비한 read model로 전환한다.

## 주요 이벤트 계약 초안

상세 JSON 계약은 `docs/msa-event-contracts-v1.json`에 둔다.

| 이벤트 | Producer | 주요 Consumer | 목적 |
| --- | --- | --- | --- |
| `payment.succeeded.v1` | Payment | Reservation, Notification, Reporting | 결제 성공 후 예약 확정/알림/매출 집계 |
| `payment.failed.v1` | Payment | Reservation, Notification, Reporting | 결제 실패 후 예약 실패 보상 및 실패 집계 |
| `reservation.confirmed.v1` | Reservation | Ticket, Notification, Reporting | 예약 확정 후 티켓 발급/알림/read model 반영 |
| `reservation.cancelled.v1` | Reservation | Ticket, Notification, Reporting | 예약 취소 후 티켓 취소/알림/read model 반영 |
| `reservation.failed.v1` | Reservation | Notification, Reporting | 예약 실패 후 사용자 안내와 실패 집계 |
| `reservation.expired.v1` | Reservation | Notification, Reporting | 예약 만료 후 사용자 안내와 만료 집계 |
| `ticket.issued.v1` | Ticket | Notification, Reporting | 티켓 발급 완료 알림 및 티켓 집계 |
| `ticket.cancelled.v1` | Ticket | Notification, Reporting | 티켓 취소 완료 알림 및 티켓 집계 |
| `payment.refund.completed.v1` | Payment | Reservation, Ticket, Notification, Resale, Reporting | 환불 완료 후 예약/티켓 취소/취소표 offer/환불 집계 |
| `game.changed.v1` | Game/BookingOps | Notification, Reservation, Reporting | 경기 취소/연기/오픈 일정 변경 전파 |
| `resale.offer.issued.v1` | Resale | Notification, Payment, Reporting | 취소표 offer 발행 및 결제 유도 |
| `notification.send.requested.v1` | Any domain | Notification | 알림 발송 요청 표준화 |

## 이벤트 공통 envelope

모든 도메인 이벤트는 아래 공통 필드를 가진다.

| 필드 | 설명 |
| --- | --- |
| `eventId` | UUID 또는 outbox id 기반 전역 유니크 ID |
| `eventType` | 예: `payment.succeeded.v1` |
| `eventVersion` | 정수. 최초 버전은 `1` |
| `occurredAt` | 도메인 상태 변경이 확정된 시각 |
| `producer` | 이벤트 발행 도메인 |
| `aggregateType` | `PAYMENT`, `TICKET`, `GAME` 등 |
| `aggregateId` | 집계 루트 ID 또는 business id |
| `dedupeKey` | 소비자 멱등 처리 기준 |
| `traceId` | 요청/배치 추적 ID |
| `payload` | 이벤트별 payload |

## Outbox 표준 방향

**목표**

- 도메인 상태 변경과 이벤트 저장을 같은 트랜잭션으로 묶는다.
- 외부 발송은 트랜잭션 밖에서 비동기 처리한다.
- 같은 이벤트가 여러 번 소비되어도 결과가 같도록 dedupe key를 강제한다.

**제안 테이블: `domain_event_outbox`**

| 컬럼 | 설명 |
| --- | --- |
| `id` | outbox row id |
| `event_id` | 외부에 노출되는 이벤트 ID |
| `event_type` | 이벤트 타입 |
| `event_version` | 이벤트 버전 |
| `aggregate_type` | 집계 타입 |
| `aggregate_id` | 집계 ID |
| `dedupe_key` | 중복 발행/소비 방지 키 |
| `payload_json` | 직렬화된 payload |
| `status` | `PENDING`, `PUBLISHING`, `PUBLISHED`, `FAILED`, `DEAD_LETTER` |
| `attempt_count` | 발행 시도 횟수 |
| `next_retry_at` | 다음 재시도 시각 |
| `last_error` | 마지막 실패 사유. 민감정보 제외 |
| `created_at` | 생성 시각 |
| `published_at` | 발행 완료 시각 |

**상태 규칙**

- `PENDING -> PUBLISHING -> PUBLISHED`
- `PUBLISHING -> FAILED` 가능
- `FAILED -> PENDING` 재시도 가능
- 최대 재시도 초과 시 `DEAD_LETTER`
- `PUBLISHED`와 `DEAD_LETTER`는 운영자 수동 조치 없이는 변경하지 않는다.

**dedupe key 규칙**

- 결제 성공: `payment:{paymentRequestId}:succeeded:v1`
- 결제 실패: `payment:{paymentRequestId}:failed:v1`
- 티켓 발급: `ticket:{ticketNumber}:issued:v1`
- 환불 완료: `payment:{paymentRequestId}:refund-completed:v1`
- 경기 변경: `game:{gameId}:changed:{changeSequence}:v1`
- 취소표 offer: `resale-offer:{offerId}:issued:v1`
- 알림 요청: `notification:{userId}:{sourceEventType}:{sourceEventId}:v1`

## 강한 의존 지점

| 현재 위치 | 강한 의존 | 분리 위험 | port/interface 후보 |
| --- | --- | --- | --- |
| `PaymentService` | `ReservationService`, 결제 후속 처리 포트 | 결제 분리 시 예약 상태 전이와 후속 이벤트 순서가 흔들릴 수 있음 | `ReservationPaymentPort`, payment-owned event contract |
| `ReservationService` | Pricing services, Seat repository, realtime publisher | 예매 코어가 가격/실시간 전파와 결합 | `PricingQuotePort`, `SeatHoldPort`, `SeatEventPort` |
| `TicketService` | Payment/Reservation 직접 참조 | Ticket 분리 시 결제/예약 엔티티 공유가 어려움 | `TicketIssueCommand`, `TicketCancellationCommand` |
| `ResaleService` | Game/Seat/Reservation/Pricing/Notification 직접 참조 | 취소표 offer가 결제/예매/알림 정책과 결합 | `ResalePaymentPort`, `ResaleNotificationPort` |
| `GroupBookingService` | SpecialBooking/Payment/Ticket/Reservation 직접 사용 | 운영 판매 채널 분리 시 트랜잭션 범위가 커짐 | `SalesReservationPort`, `SalesTicketPort` |
| `BookingHistoryService` | Reservation/Payment/Ticket repository 직접 조회 | 조회 모델이 여러 도메인 DB에 의존 | `BookingHistoryReadModel` |
| `AdminOpsReportService` | Game/Seat/Payment/Settlement 직접 조회 | Reporting 분리 시 원장 DB 직접 조회 불가 | `ReportingProjection` |
| `SeasonPassPortalService` | Ticket repository 직접 조회 | Membership과 Ticket 경계가 섞임 | `SeasonPassTicketReadPort` |

## 모놀리스 내부 포트 적용 현황

실제 MSA 전환 전까지는 외부 네트워크 호출을 만들지 않고, 먼저 모놀리스 내부에서 직접 서비스 호출을 포트로 감싼다.

| 적용 위치 | 포트 | 현재 adapter | 다음 전환 후보 |
| --- | --- | --- | --- |
| `PaymentService` | `PaymentTicketPort` | `TicketService` | `reservation.confirmed.v1`, `payment.refund.completed.v1` 소비 기반 발권/취소 |
| `PaymentService` | `PaymentNotificationPort` | `NotificationRequestPort` | `notification.send.requested.v1` outbox 발행 |
| `PaymentService` | `PaymentResalePort` | `ResaleService` | `payment.refund.completed.v1` 기반 취소표 offer 발행 |
| `PaymentService` | `PaymentSeatEventPort` | `SeatEventPublisher` | payment-owned event contract 또는 Reservation/Seat 이벤트로 정규화 |
| Game/Ticket/Resale/SupportInquiry | `NotificationRequestPort` | `notification_request_outbox` | `notification.send.requested.v1` 외부 소비자 전환 |
| Payment/Reservation/Notification delivery | `OperationalMetricsPort` | `OpsMetrics` | Reporting/observability projection 또는 metrics sidecar |

현재 포트는 네트워크 경계가 아니라 컴파일 경계다. 따라서 기능 동작은 그대로 유지하되, 테스트와 코드 리뷰에서 Payment가 어떤 외부 후속 처리를 요청하는지 명확히 볼 수 있게 한다.

## Notification 분리 v1 진행 상태

- `NotificationRequestPort`는 알림을 즉시 저장하지 않고 `notification_request_outbox`에 `notification.send.requested.v1` 요청을 저장한다.
- outbox payload는 `userId`, `type`, `title`, `body`, `targetType`, `targetId`, `dedupeKey`를 최소 계약으로 사용한다.
- outbox row는 `eventId`, `eventType`, `eventVersion`, `sourceType`, `sourceId`, `dedupeKey`, `payloadJson`, `status`, `attemptCount`, `nextRetryAt`, `lastError`를 가진다.
- 현재는 모놀리스 내부 scheduler가 outbox를 소비해 `UserNotificationService`로 전달한다.
- 다음 단계에서 Notification service를 별도 프로세스로 분리할 때는 같은 outbox/event 계약을 메시지 브로커 또는 polling consumer로 옮긴다.

## Reporting 분리 준비 v1 진행 상태

- `ReportingReadPort`는 운영 리포트/정산/PG 대사 화면이 필요한 원천 데이터를 read snapshot으로 제공한다.
- `RepositoryReportingReadAdapter`는 현재 모놀리스 저장소를 조회하지만, Reporting 서비스 코어는 Payment, Notification, Reservation 저장소를 직접 참조하지 않는다.
- projection snapshot은 `integration.reporting.projection` 경계에 두어 실제 분리 시 별도 Reporting read model 또는 이벤트 projection으로 교체할 수 있게 한다.
- 아직 `AdminSettlementService`는 `GameSettlement`와 `Game` 엔티티 관계 때문에 Game 저장소를 직접 사용한다. 정산 마감 소유권을 별도 Reporting 서비스로 옮기는 시점에 settlement aggregate 또는 command API 경계를 다시 정리한다.
- 관리자 리포트 API의 `GameStatus`, `SeatGrade`, `BookingChannel` 응답 계약은 기존 프론트 호환을 위해 유지한다. 외부 서비스 분리 전에는 Reporting 전용 public enum으로 치환할지 별도 API versioning으로 유지할지 결정한다.

## 분리 우선순위

**1순위: Notification**

- 이유: 이미 알림 실패/재시도 상태가 있고, 다른 도메인의 핵심 트랜잭션에서 비동기로 분리하기 좋다.
- 준비 작업:
  - `notification.send.requested.v1` 소비자 구현
  - 기존 `UserNotificationService` 직접 호출 지점 이벤트 발행으로 전환
  - 알림 dedupe key와 실패 재시도 contract test 추가
- 분리 후 통신:
  - Producer는 outbox에 이벤트 저장
  - Notification service는 이벤트를 소비해 알림 저장/발송

**2순위: Payment**

- 이유: PG, 멱등성, 환불, 정산은 독립성이 높고 장애 격리가 중요하다.
- 준비 작업:
  - Reservation 상태 변경을 port/event로 분리
  - Ticket 발급 직접 호출 제거
  - 환불 완료 이벤트로 Ticket/Resale/Notification이 후속 처리
- 분리 후 통신:
  - Payment API는 payment request/approval/refund만 소유
  - Reservation/Ticket은 Payment 이벤트를 소비

**3순위: Ticket**

- 이유: QR/검표/선물/수령 방식은 별도 서비스로 독립 가능하다.
- 준비 작업:
  - Payment 성공 이벤트 기반 발권
  - Payment 환불 완료 이벤트 기반 티켓 취소
  - Ticket read API 계약 고정
- 분리 후 통신:
  - Ticket service는 발권/검표/선물 상태를 소유
  - Reservation/Payment 엔티티 직접 참조 제거

**4순위: Reporting**

- 이유: 운영 리포트는 read model 성격이 강해 이벤트 projection으로 분리하기 좋다.
- 준비 작업:
  - payment/ticket/reservation/game 이벤트 기반 projection 설계
  - 정산 마감 상태와 원장 대사 결과의 소유 경계 명확화
  - 관리자 리포트 API contract 고정
- 분리 후 통신:
  - Reporting service는 읽기 전용 projection DB를 사용
  - 원장 변경은 이벤트로만 반영

## 이벤트 contract test 후보

| 이벤트 | Producer test | Consumer test |
| --- | --- | --- |
| `payment.succeeded.v1` | 결제 성공 시 필수 payload와 dedupe key 생성 | Reservation이 동일 이벤트를 중복 수신해도 예약 확정이 1회만 반영 |
| `reservation.confirmed.v1` | 예약 확정 시 sourcePaymentRequestId/sourcePaymentId 포함 | Ticket이 예약 확정 이벤트를 중복 수신해도 티켓 1장만 발급 |
| `payment.failed.v1` | 결제 실패/취소 시 사유와 dedupe key 생성 | Reservation 실패와 Notification/Reporting 중복 반영 방지 |
| `reservation.cancelled.v1` | 예약 취소 시 reason/sourcePaymentRequestId 포함 | Ticket 취소와 Notification 발송이 멱등 처리 |
| `reservation.failed.v1` | 예약 실패 시 reason/sourcePaymentRequestId 포함 | Notification/Reporting이 실패 이벤트 중복 반영 방지 |
| `reservation.expired.v1` | 예약 만료 시 reason 포함 | Notification/Reporting이 만료 이벤트 중복 반영 방지 |
| `ticket.issued.v1` | 티켓 발급 시 ticketNumber/ownerUserId 포함 | Notification이 티켓 발급 알림 중복 발송 방지 |
| `ticket.cancelled.v1` | 티켓 취소 시 reason/cancelledAt 포함 | Notification/Reporting이 취소 이벤트 중복 반영 방지 |
| `payment.refund.completed.v1` | 환불 완료 시 paymentRequestId/gameId/seatId 포함 | Ticket 취소, Resale offer 발행, Notification 발송이 멱등 처리 |
| `game.changed.v1` | 경기 취소/연기 시 changeSequence 증가 | Notification/Reporting이 순서 역전 이벤트 방어 |
| `resale.offer.issued.v1` | offer 발행 시 offerExpiresAt 포함 | Notification fallback과 Payment entry 가능 여부 검증 |
| `notification.send.requested.v1` | source event 기반 dedupe key 생성 | Notification이 수신 설정과 필수 알림 정책 적용 |

## 로컬 모듈 테스트 전략

- 지금은 모놀리식 테스트를 유지한다.
- 도메인별 service test에서 외부 도메인 직접 객체 대신 port mock을 늘리는 방향으로 전환한다.
- 이벤트 payload는 JSON fixture를 `src/test/resources/contracts/events`에 둘 수 있다.
- 각 fixture는 producer test와 consumer test가 같은 파일을 사용한다.
- 실제 메시지 브로커 도입 전까지는 outbox row 생성 여부와 payload schema를 테스트한다.

## 실제 전환 전 체크리스트

- [x] Notification 직접 호출 지점을 `notification.send.requested.v1` outbox 저장으로 전환
- [ ] Payment 성공/환불 완료 이벤트 outbox 저장 구현
- [ ] Ticket 발급/취소를 Payment 이벤트 소비 방식으로 변경
- [ ] Reporting projection 테이블 설계
- [ ] 도메인별 API/event contract fixture 작성
- [ ] consumer idempotency 테스트 작성
- [ ] 장애 시 재시도와 dead letter 운영 절차 문서화
- [ ] 서비스별 소유 DB 테이블과 read-only projection 테이블 확정
- [ ] 배포 순서와 rollback 전략 확정

## 런타임 책임 이관 호환 경계

Payment entry의 Hold 준비, 조회, 보상 해제는
`reservation-service /internal/reservations/payment-entry/**`가 직접 소유한다. Payment는
이 토큰 보호 internal contract만 호출하고, backend 내부 Reservation 유스케이스 또는
Reservation 테이블을 직접 참조하지 않는다.

Reservation DB는 `reservation_game_payment_policies` projection으로 경기 시작 시각, 환불
마감 정책, 정산 마감 상태를 함께 보관한다. 따라서 payment-service는 Hold 결과에 포함된
환불 정책 snapshot을 결제 데이터에 저장하며, 기존 backend compatibility endpoint는 제거한다.

이 경계는 서비스 간 DB 소유권을 허용하는 예외가 아니다. 서비스 런타임 코드의
cross-service JOIN과 schema 직접 접근은 별도 ownership 검사에서 계속 금지한다.

## 자동 점검

MSA 준비 문서와 이벤트 계약 JSON이 최소 필수 항목을 유지하는지 아래 명령으로 확인한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-msa-readiness.ps1
```

도메인 간 직접 import가 현재 기준선보다 늘어나지 않았는지는 아래 명령으로 확인한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-domain-dependency-baseline.ps1
```

기준선은 `docs/msa-domain-dependency-baseline.json`에 저장한다. 새 직접 의존이 정말 필요한 경우에는 먼저 port/interface 또는 이벤트 전환이 불가능한지 검토하고, 의도적인 변경일 때만 아래 명령으로 기준선을 갱신한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-domain-dependency-baseline.ps1 -UpdateBaseline
```

시간 의존 로직이 새로 직접 시스템 시간에 묶이지 않았는지는 아래 명령으로 확인한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-time-dependency-baseline.ps1
```

기준선은 `docs/time-dependency-baseline.json`에 저장한다. 새 직접 시간 호출이 필요한 경우에는 먼저 `Clock` 주입이 가능한지 검토하고, 의도적인 예외일 때만 아래 명령으로 기준선을 갱신한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-time-dependency-baseline.ps1 -UpdateBaseline
```

점검 항목:

- 핵심 도메인 경계가 문서에 남아 있는지 확인
- 필수 이벤트 계약이 JSON과 문서에 모두 존재하는지 확인
- 공통 이벤트 envelope 필드가 누락되지 않았는지 확인
- Outbox 상태와 분리 우선순위가 문서에 남아 있는지 확인
- 도메인 간 직접 import가 기준선보다 늘어나지 않았는지 확인
- 직접 시스템 시간 호출이 기준선보다 늘어나지 않았는지 확인

## 현재 결론

### 구단별 시즌권 배정 자격

고정 좌석 점유는 reservation-service 소유 `reservation_season_seats`에서 처리합니다. backend의 구단·시즌 멤버십 판정 후 내부 API로 배정하며, 경기 좌석 조회 및 기존 예약/관리자 배정은 game 도메인의 `SeasonSeatProtectionPort`를 통해 점유 상태를 확인합니다. membership → game 의존 증가는 경기별 좌석을 물리 좌석으로 해석하는 읽기 조합에 한정합니다. 서비스 간 DB JOIN이나 공통 DB 쓰기는 추가하지 않습니다.

`SpecialBookingService`의 시즌권 좌석 배정은 `MembershipEligibilityService`의 읽기 전용 자격 판정을 사용합니다. 구단·시즌이 다른 사용자의 시즌권 발권을 막기 위해 specialbooking → membership 의존을 1개 파일에 한정해 허용합니다. 멤버십 데이터 쓰기나 서비스 소유 DB 간 JOIN을 추가하지 않습니다.

### 예매 오픈 정책 검증 경계

`BookingAdmissionService`는 대기열 발급 및 gateway 좌석 선점 접근에 공통으로 쓰이는 backend 입장 정책입니다. 경기 상태와 구장 마감 정책, 선예매 자격을 읽기 위해 reservation → game 및 reservation → pricing 의존을 각 1개 파일에서 추가합니다. 직접 쓰기나 shared DB 소유권 확장은 없으며, 이 명시적 정책 조합에 한해서 의존 기준선을 갱신합니다.

지금 당장 MSA로 분리하지 않는다. 먼저 Notification을 이벤트 소비자로 분리할 수 있게 Outbox 표준을 도입하고, 이후 Payment, Ticket, Reporting 순서로 경계를 단단히 만든다. 이 순서가 현재 코드의 결합도를 가장 적게 흔들면서 운영 안정성을 높이는 경로다.
