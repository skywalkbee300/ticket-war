# MSA Full Runtime Cutover v1

## 전환 원칙

- 독립 서비스가 사용자 권한, Public DTO, 상태 전이와 데이터를 모두 소유한 경로만 직접 전환한다.
- 미완성 경로는 backend BFF에 남기며 Nginx 설정만으로 선행 전환하지 않는다.
- Payment → Reservation → Ticket 순서로 전환하고 각 단계마다 rollback 가능한 커밋을 유지한다.
- Gateway가 검증한 사용자 ID와 역할 외의 클라이언트 신뢰 헤더는 사용하지 않는다.

## Payment 단계

- 결제 진입 직후 payment-service에 결제 스냅샷을 생성하여 checkout 직접 라우팅이 신규 결제를 즉시 조회할 수 있게 한다.
- 환불 가능 마감 시각과 정산 마감 여부는 payment-service 결제 스냅샷에 저장하며, 환불 가능 목록은 payment-service가 직접 제공한다.
- 실제 PG 취소 호출과 배치 취소의 전체 사전 검증이 이관되기 전까지 cancel 명령은 BFF 경로를 유지한다.

- 영수증과 sandbox 성공·실패 및 batch action은 payment-service가 소유한다.
- action API는 결제 projection의 userId를 확인하고 타인의 결제는 404로 숨긴다.
- `PAYMENT_PUBLIC_SANDBOX_ACTIONS_ENABLED=true`인 환경에서만 클라이언트 action을 허용한다.
- Payment entry는 Reservation 계약 이전 전까지 BFF에 남기되, 생성된 결제 projection은 즉시
  payment-service에 동기화한다. checkout prepare/complete와 환불 가능 목록은 직접 라우팅한다.

## Rollback

- `docker-compose.gateway-cutover.yml`을 제거하면 모든 선택적 direct route가 backend로 복구된다.

## Reservation 단계

- reservation-service에는 사용자 소유권과 active hold 상태를 검증하는
  `DELETE /api/v1/reservations/{id}/hold` 계약이 준비되어 있다. 다만 경기별 취소 마감
  projection이 서비스 DB에 이관되기 전까지 Gateway는 backend BFF로 라우팅한다.
- Hold 생성과 batch Hold는 대기열 active session, Redis 원자 선점, 가격 snapshot 계약을
  reservation-service가 모두 소유하기 전까지 backend BFF를 유지한다.
- 직접 Hold 전환 시 Gateway는 `/_gateway/auth/reservation-access` 서브리퀘스트로 대기열
  토큰을 검증하고, 검증된 `userId`와 토큰의 `gameId`를 각각
  `X-Authenticated-User-Id`, `X-Authenticated-Game-Id`로 전달해야 한다. reservation-service는
  요청 body의 `gameId`가 이 값과 다르면 거부해야 한다.
- 다른 사용자의 예약 ID로 해제를 요청하면 존재 여부를 노출하지 않고 `404`를 반환한다.

Payment의 `success/fail` client action은 sandbox 전용 direct route다. 실제 환불에 사용되는
`cancel`은 경기별 환불 마감 정책을 payment-service가 소유하기 전까지 backend BFF에서
처리한다. 이를 우회해 direct route로 확장하면 안 된다.

Payment checkout의 `prepare/complete`는 payment-service가 서명 토큰과
`payment_checkout_sessions` 1회성 세션을 함께 검증한다. Gateway cutover에서는 두 API를
payment-service로 직접 라우팅하며, 중복 complete 요청은 거부한다. 결제 완료 응답의 예약과
좌석 상태는 Kafka Saga가 확정하기 전까지 `PAYMENT_PENDING/HELD`로 표시한다.
live provider의 complete는 브라우저 결과를 신뢰하지 않고 거부하며, 검증된 webhook만
최종 결제 상태를 변경할 수 있다. cutover profile에서는 checkout token secret 설정이 필수다.

## Saga timeout 감시

- `PAYMENT_SAGA_WATCHDOG_ENABLED=true`이면 payment-service가 장시간 진행되지 않은
  `WAITING_RESERVATION`, `WAITING_TICKET`, `COMPENSATING` Saga를 찾는다.
- 기본 임계값은 300초이며, 감지된 Saga는 `MANUAL_REQUIRED`로 이동해 기존 관리자
  재시도/보상 API에서 복구할 수 있다.
- 기본 프로필에서는 비활성화하고 cutover 프로필에서만 활성화해 monolith fallback과
  중복 감시하지 않는다.
- Payment action만 중단하려면 `PAYMENT_PUBLIC_SANDBOX_ACTIONS_ENABLED=false`로 변경한다.
- 데이터 검증이 끝나기 전에는 backend 원본 테이블과 compatibility 경로를 삭제하지 않는다.

## Ticket 단계

- ticket-service는 사용자 소유 티켓 목록/상세 조회와 모바일 QR 서명 토큰 생성을 위한
  Public projection 계약을 소유한다.
- 발권 요청에는 경기, 좌석, 가격, 수령 방식 snapshot을 포함해 ticket-service가 다른
  서비스 DB를 조회하지 않고 사용자 티켓을 구성할 수 있게 한다.
- Kafka `reservation.confirmed.v1`이 REST 발권보다 먼저 티켓을 생성해도, 이후 동일한
  `paymentRequestId`의 REST 발권 요청은 중복 발권 없이 비어 있는 projection만 보강한다.
- ticket-service와 backend 검표기가 같은 QR 서명 토큰을 해석하도록 `TICKET_QR_SECRET`을
  동일하게 주입해야 한다.
- 선물 수락/거절/회수와 관리자 검표 계약이 ticket-service에 구현되어도 사용자 티켓을 읽는
  backend compatibility 경로가 남아 있는 동안에는
  Gateway의 `/api/v1/tickets/**` 경로를 backend BFF에 유지한다. 조회 API만 먼저 직접
  전환하면 선물 상태와 QR nonce가 서로 달라질 수 있으므로 금지한다.
- MSA 모드에서도 backend의 선물/검표 호환 projection은 당분간 함께 갱신한다. Ticket Public
  명령 이관이 완료된 뒤에만 이 dual-write를 제거한다.
- 선물 요청·수락·거절·회수·만료 상태는 ticket-service의 `ticket_gifts` 테이블이 소유한다.
  수신자 이메일 해석은 계정 DB를 직접 조회하지 않고 전용 토큰으로 보호된 backend 사용자
  디렉터리 계약을 호출한다.
- 선물 수락은 `owner_user_id` 변경과 QR nonce 교체를 한 트랜잭션에서 처리한다. 선물 상태
  변경은 ticket outbox 이벤트로 발행되고 notification-service가 대상 사용자 알림으로
  변환한다.
- 만료된 선물은 사용자 액션 트랜잭션에서 예외와 함께 롤백하지 않도록 별도 스케줄러가 잠금 후
  만료 처리한다.
- 관리자 QR 검표는 ticket-service가 서명, QR 버전, 현재 nonce, 모바일 QR 수령 방식과 티켓
  상태를 잠금 트랜잭션 안에서 검증한다. `MSA_TICKET_ENABLED=true`이면 backend BFF는 internal
  검표 계약으로 명령을 위임하고 성공·실패 통계만 compatibility projection에 기록한다.
- internal 검표 실패는 HTTP 오류 본문 문구가 아니라 `TICKET_QR_INVALID`,
  `TICKET_CANCELLED`, `TICKET_ALREADY_CHECKED_IN` 같은 안정적인 `errorCode`로 전달한다.
- 검표 통계 저장소가 ticket-service로 이관되기 전에는 Gateway의 관리자 검표 경로도 backend
  BFF를 유지한다. 이 경계 덕분에 상태 전이는 ticket-service가 소유하면서 기존 운영 통계는
  유실되지 않는다.
- 시즌권, 초대권, 현장, 단체 같은 특수 예매의 발권·취소도 `PaymentTicketPort`를 사용한다.
  따라서 Ticket cutover flag가 켜진 상태에서 특수 예매가 backend `TicketService`를 직접
  호출해 독립 서비스 상태를 우회하지 않는다.
- 특수 예매의 외부 발권 성공 뒤 backend 로컬 트랜잭션이 실패한 경우에는 ticket outbox/Saga
  재처리 또는 취소 보상이 필요하다. compatibility projection 제거 전까지 이 불일치 건을
  운영 복구 대상으로 추적한다.
- 시즌권 포털, 사용자 예매 이력, 특수 예매 조회는 전용 projection port로 전환됐다.
  `MSA_TICKET_ENABLED=true`이면 reservation ID 배치 계약 또는 현재 소유자 계약으로
  ticket-service를 조회하며 backend `TicketRepository`를 직접 읽지 않는다.
- `SeasonPassPortalService`는 전용 projection port로 전환되어 Ticket cutover flag가 켜지면
  ticket-service의 현재 소유자 티켓을 조회한다. 수락 전 선물 수신자는 공개 내 티켓 화면에는
  표시될 수 있지만 시즌권 보유 projection에는 포함하지 않는다.
- reservation ID 배치 projection은 티켓 번호, 상태, 발급·검표·취소 시각만 제공한다. QR,
  선물 참여자와 소유자 정보는 예매 이력 계약에 노출하지 않는다.
- 남은 Ticket compatibility 부채는 MSA 모드에서도 외부 발권·취소 성공 뒤 backend 로컬
  projection을 함께 갱신하는 `PaymentTicketRuntimeAdapter` dual-write다. 모든 사용자·운영
  조회와 검표 통계 소유권이 ticket-service로 이관된 뒤 제거한다.
