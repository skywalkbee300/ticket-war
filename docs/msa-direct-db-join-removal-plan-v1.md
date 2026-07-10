# MSA Direct DB JOIN Removal Plan v1

이 문서는 서비스별 schema 분리 전에 남아 있는 direct DB JOIN 부채를 명시한다. payment-service와 ticket-service는 snapshot 컬럼과 command snapshot으로 직접 JOIN 부채를 제거했고, 남은 항목은 reservation-service의 seat 상태 전환과 reporting-service의 projection 예외다.

## Tracking Key

문서와 검사 스크립트는 `service:table` 키를 사용한다.

## Current Removal Targets

| Tracking key | 현재 이유 | 대체 방식 | 제거 예정 단계 |
| --- | --- | --- | --- |
| `reservation-service:seats` | reservation-service가 예약 상태 변경 시 seat 상태와 reservation 상태를 함께 맞춘다. | seat availability를 reservation ownership으로 명확히 이관하거나 seat availability projection/event로 대체 | DB/schema 분리 후속 또는 이벤트/Saga 전환 패키지 |

## Removed Targets

| Tracking key | 제거 방식 |
| --- | --- |
| `payment-service:reservations` | `payments.game_id`, `payments.seat_id`, `payments.user_id` snapshot으로 대체 |
| `ticket-service:payments` | `tickets.payment_request_id` snapshot과 issue command의 `paymentId`로 대체 |
| `ticket-service:reservations` | `tickets.user_id`, `tickets.game_id`, `tickets.seat_id` snapshot과 issue command의 `reservationStatus`, `paymentStatus` 검증으로 대체 |

## Reporting Exception

`reporting-service`는 read projection이 아직 분리되지 않았기 때문에 `payments`, `reservations`, `seats`, `games`를 JOIN할 수 있다. 다만 이것은 운영 리포트 read model로 전환될 때 제거하거나 reporting 전용 projection table로 대체해야 한다.

## Guardrail

- 새 service가 `readTables`에 있는 외부 테이블을 직접 `JOIN`하면 `directJoinRemovalTarget`에 등록해야 한다.
- 등록한 target은 이 문서에 `service:table` 키로 제거 계획을 남겨야 한다.
- 소유 테이블 JOIN은 허용한다.
- reporting projection JOIN은 전환기 예외로 허용한다.

## Next Step

다음 `feat: MSA 이벤트/Saga 책임 이관 패키지 v1`에서는 남은 reservation-seat 전환 책임과 reporting projection을 broker/event 기반으로 좁힌다.
