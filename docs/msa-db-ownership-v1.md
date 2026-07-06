# MSA Shared DB Ownership v1

이 문서는 독립 서비스 1차 분리 이후에도 하나의 PostgreSQL schema를 공유하는 과도기 기준을 정리한다.

완전한 MSA에서는 서비스별 DB가 분리되어야 하지만, 현재 단계에서는 기존 도메인 기능을 유지하면서 서비스 경계를 안전하게 넓히기 위해 Shared DB 접근 allowlist를 둔다.

## 기본 원칙

- 신규 독립 서비스는 backend monolith package를 직접 import하지 않는다.
- 독립 서비스는 문서화된 소유 테이블 또는 허용 참조 테이블만 직접 접근한다.
- 다른 도메인 상태 변경은 가능하면 internal API 또는 domain event/outbox 계약으로 이동한다.
- Reporting은 운영 리포트 특성상 읽기 참조 범위가 넓을 수 있지만, 쓰기 대상은 리포트/감사 테이블로 제한한다.
- Shared DB 접근은 다음 분리 단계에서 서비스 전용 DB 또는 read model로 대체한다.
- 실제 검사 기준은 `docs/msa-db-ownership-map-v1.json`을 단일 소스로 사용한다.
- schema-separated mode 전환 기준은 `docs/msa-db-ownership-split-v1.md`를 따른다.

## 소유 테이블과 허용 참조

| 서비스 | 소유 테이블 | 허용 참조 | 쓰기 허용 |
| --- | --- | --- | --- |
| `notification-service` | `notification_request_outbox`, `user_notifications`, `notification_preferences` | `users` | 소유 테이블만 |
| `reporting-service` | `game_settlements`, `admin_audit_logs` | `games`, `seats`, `reservations`, `payments`, `user_notifications`, `support_inquiries`, `stadium_reservation_policies` | `game_settlements`, `admin_audit_logs` |
| `payment-service` | `payments`, `payment_service_webhook_events`, `payment_domain_event_outbox` | `reservations` | 소유 테이블만 |
| `reservation-service` | `reservations`, `reservation_domain_event_outbox` | `seats` | `reservations`, `reservation_domain_event_outbox`, `seats` |
| `ticket-service` | `tickets`, `ticket_domain_event_outbox` | `reservations`, `payments` | 소유 테이블만 |

## 전환 공통 테이블

| 테이블 | 목적 | 소유 기준 |
| --- | --- | --- |
| `domain_event_consumer_inbox` | outbox 이벤트를 소비하는 consumer별 멱등 처리 ledger | MSA 전환 공통 테이블. broker 도입 전까지 backend relay/consumer가 사용하고, 후속 단계에서 서비스별 inbox 또는 broker consumer store로 분리한다. |

## 차단 기준

- 독립 서비스가 allowlist 밖 테이블명을 source code에서 직접 참조하면 preflight가 실패한다.
- 독립 서비스가 쓰기 허용 목록 밖 테이블에 `INSERT`, `UPDATE`, `DELETE`를 수행하면 preflight가 실패한다.
- 독립 서비스가 `com.ticketwar.backend` package를 import하면 preflight가 실패한다.
- 신규 테이블을 도입할 때는 이 문서의 소유 테이블 또는 허용 참조에 먼저 반영해야 한다.
- 임시 예외가 필요하면 PR 본문에 이유와 제거 예정 이슈를 남긴다.

## 다음 단계

- Notification: 전용 DB 또는 outbox relay DB로 이동한다.
- Reporting: CQRS read model 또는 replica/read store로 분리한다.
- Payment: 결제 DB를 소유하고 Reservation/Ticket에는 event 계약으로 결과를 전달한다.
- Reservation/Ticket: 좌석 선점, 예약, 발권 상태 변경을 서비스별 DB와 domain event로 분리한다.
