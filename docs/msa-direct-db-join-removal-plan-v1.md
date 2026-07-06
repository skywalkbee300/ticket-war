# MSA Direct DB JOIN Removal Plan v1

이 문서는 서비스별 schema 분리 전에 남아 있는 direct DB JOIN 부채를 명시한다. 목표는 지금 당장 모든 JOIN을 제거하는 것이 아니라, 제거 대상과 대체 방식을 계약으로 고정해서 다음 이벤트/Saga 패키지에서 누락 없이 치우는 것이다.

## Tracking Key

문서와 검사 스크립트는 `service:table` 키를 사용한다.

## Current Removal Targets

| Tracking key | 현재 이유 | 대체 방식 | 제거 예정 단계 |
| --- | --- | --- | --- |
| `payment-service:reservations` | payment-service가 payment snapshot 조회 시 reservation id와 game/user context를 함께 읽는다. | 결제 요청 생성 시 reservation snapshot 저장 또는 reservation-service internal API 조회 | 이벤트/Saga 전환 패키지 |
| `reservation-service:seats` | reservation-service가 예약 상태 변경 시 seat 상태와 reservation 상태를 함께 맞춘다. | seat availability를 reservation ownership으로 명확히 이관하거나 seat availability projection/event로 대체 | DB/schema 분리 후속 또는 이벤트/Saga 전환 패키지 |
| `ticket-service:payments` | ticket-service가 payment request id 기준 티켓 조회와 발급 검증을 위해 payment를 참조한다. | payment event payload에 ticket issue에 필요한 payment snapshot 포함 | 이벤트/Saga 전환 패키지 |
| `ticket-service:reservations` | ticket-service가 발권 시 reservation/user/seat context를 직접 조합한다. | reservation confirmed event payload 또는 ticket issue command에 reservation snapshot 포함 | 이벤트/Saga 전환 패키지 |

## Reporting Exception

`reporting-service`는 read projection이 아직 분리되지 않았기 때문에 `payments`, `reservations`, `seats`, `games`를 JOIN할 수 있다. 다만 이것은 운영 리포트 read model로 전환될 때 제거하거나 reporting 전용 projection table로 대체해야 한다.

## Guardrail

- 새 service가 `readTables`에 있는 외부 테이블을 직접 `JOIN`하면 `directJoinRemovalTarget`에 등록해야 한다.
- 등록한 target은 이 문서에 `service:table` 키로 제거 계획을 남겨야 한다.
- 소유 테이블 JOIN은 허용한다.
- reporting projection JOIN은 전환기 예외로 허용한다.

## Next Step

다음 `feat: MSA 이벤트/Saga 전환 패키지 v1`에서 결제 성공 이벤트 payload와 reservation/ticket/seat availability snapshot 계약을 확장한 뒤, 위 direct JOIN 대상부터 제거한다.
