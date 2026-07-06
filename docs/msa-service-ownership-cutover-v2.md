# MSA Service Ownership Cutover v2

이 문서는 backend가 결제, 예약, 티켓 상태 전이를 직접 소유하던 구조에서 분리 서비스가 런타임 책임을 갖는 구조로 전환하는 기준을 정리한다.

## 목표

- backend는 사용자-facing API, 인증, orchestration/facade 역할을 유지한다.
- payment-service는 결제 상태 전이와 결제 이벤트 발행을 담당한다.
- reservation-service는 결제 결과에 따른 예약 확정, 실패, 취소 전이를 담당한다.
- ticket-service는 발권, 티켓 취소, 검표 전이를 담당한다.
- backend는 feature flag가 켜진 path에서 ticket-service 소유 데이터를 직접 조회해 중복/취소 여부를 판단하지 않는다.

## Ticket Runtime Ownership

ticket-service enabled path 기준:

- backend `PaymentTicketRuntimeAdapter`는 티켓 발권 요청을 ticket-service로 전달한다.
- 중복 발권 여부는 ticket-service가 `paymentRequestId` 기준으로 판단한다.
- backend는 `TicketRepository.findByPaymentId`로 티켓 존재 여부를 선조회하지 않는다.
- 환불/취소 시 backend는 `paymentRequestId` 기준 티켓 취소 API를 호출한다.
- 티켓이 아직 발급되지 않은 결제라면 ticket-service가 `TICKET_NOT_ISSUED` no-op 응답을 반환한다.
- backend는 ticket-service 응답이 `applied=false`, `duplicate=false`이고 허용된 no-op도 아니면 consumer가 성공 처리되지 않도록 예외로 전환한다.
- ticket-service는 취소 이벤트 payload에 `paymentRequestId`를 포함해 Saga, Reporting, Notification 추적성을 유지한다.
- ticket-service의 취소용 `FOR UPDATE`는 `tickets` row만 잠그도록 `FOR UPDATE OF t`를 사용한다.
- 발권 후보 조회는 `payments`, `reservations` 상태를 검증하되 cross-domain row lock을 걸지 않는다. 중복 발권 방어는 `tickets.payment_id`, `tickets.reservation_id` 유니크 제약과 ticket-service 멱등 응답이 담당한다.

## Internal API Contract

ticket-service는 아래 internal API를 제공한다.

- `POST /internal/tickets/issue`
- `POST /internal/tickets/{ticketNumber}/cancel`
- `POST /internal/tickets/by-payment/{paymentRequestId}/cancel`
- `POST /internal/tickets/{ticketNumber}/check-in`

`by-payment` 취소 API는 backend가 티켓 번호를 모르는 결제/환불 흐름에서 사용한다. 티켓 번호 조회 책임을 backend에 다시 가져오지 않는 것이 핵심이다.

## Feature Flag Behavior

- `MSA_TICKET_ENABLED=false`: 기존 backend local adapter가 발권/취소를 처리한다.
- `MSA_TICKET_ENABLED=true`: backend는 ticket-service internal API를 호출한다.
- service 호출 실패는 `UPSTREAM_SERVICE_UNAVAILABLE`로 변환하고 traceId를 통해 추적한다.

## Remaining Boundaries

이번 단계는 런타임 책임 이관에 초점을 둔다. 다음 단계에서 줄여야 할 잔여 경계는 아래와 같다.

- ticket-service의 shared DB read JOIN 제거
- payment-service, reservation-service, ticket-service의 schema-separated mode 실제 적용
- broker 기반 event relay 전환
- service별 DB user 권한 분리

## Verification

`scripts/msa/check-service-ownership-cutover.ps1`는 아래 조건을 검사한다.

- backend ticket runtime adapter가 `TicketRepository`에 의존하지 않는지
- backend ticket runtime adapter가 `findByPaymentId`로 티켓을 선조회하지 않는지
- backend가 `cancelByPaymentRequestId` internal client를 사용하는지
- backend가 ticket-service 거절 응답을 무시하지 않고 실패로 전환하는지
- ticket-service가 `by-payment` 취소 API와 `TICKET_NOT_ISSUED` no-op을 제공하는지
- ticket-service 취소 이벤트가 `paymentRequestId`를 유지하는지
- ticket-service 잠금 조회가 조인된 `payments`, `reservations` row까지 잠그지 않도록 `FOR UPDATE OF t`만 사용하는지
