# 안정성/성능/명세 기반 패키지 v2

## 목적

기능 확장 이후 예매/결제/티켓/단체 관람/취소표/알림 흐름에서 반복되는 시간 의존성, 만료 배치, 관리자 조회, 정산성 조회의 안정성을 높인다.

## Clock 주입 대상

| 영역 | 적용 내용 | 기대 효과 |
| --- | --- | --- |
| PaymentService | 결제 timeout, 환불 deadline, 이벤트 발생 시각을 `Clock` 기준으로 계산 | 결제/환불 테스트가 실행 시각에 덜 흔들림 |
| ReservationService | Hold 만료, checkout grace, 관리자 강제해제 시각을 `Clock` 기준으로 계산 | Hold/만료/취소 테스트 안정화 |
| TicketService | 선물 만료, 검표, 취소, 티켓 응답 시각을 `Clock` 기준으로 계산 | 선물/검표 테스트 안정화 |
| GroupBookingService | 단체 block/결제 요청 만료와 경기 유효성 판단을 `Clock` 기준으로 계산 | 단체 block 만료 테스트 안정화 |

## 추가 인덱스 기준

| 인덱스 | 주요 사용 쿼리 | 목적 |
| --- | --- | --- |
| `idx_reservations_user_id_desc` | 내 예매 히스토리 | 사용자별 최신 예약 조회 최적화 |
| `idx_reservations_user_game_status_hold` | 사용자별 경기 구매 한도/active hold 카운트 | Hold/구매 제한 판단 최적화 |
| `idx_reservations_game_status_user` | 경기 취소/연기 알림 대상 사용자 조회 | 경기별 예약자 추출 최적화 |
| `idx_reservations_booking_channel_game_status` | 특수 예매/현장/단체 조회 | 판매 채널 운영 조회 최적화 |
| `idx_payments_reservation_id` | 예약별 결제 이력 조회 | 마이 예매/티켓 상세 조회 최적화 |
| `idx_payments_status_responded_id` | 성공 결제/환불 가능 결제/운영 리포트 | 결제 상태 기반 최신순 조회 최적화 |
| `idx_group_booking_assigned_expiry` | 단체 결제 요청 만료 배치 | 만료 대상 스캔 최적화 |
| `idx_group_booking_status_id_desc` | 관리자 단체 요청 상태 조회 | 상태별 운영 목록 조회 최적화 |
| `idx_user_notifications_unread_by_user` | 사용자 unread count | 읽지 않은 알림 카운트 최적화 |
| `idx_admin_audit_logs_action_created_id` | 감사로그 action + 기간 조회 | 운영 감사로그 검색 최적화 |

## DTO sync 체크 v2 방향

현재 `scripts/spec/check-api-dto-sync.ps1`은 핵심 계약의 백엔드 DTO, 프론트 타입, API client 참조 존재 여부를 검증한다.
이번 패키지에서는 계약 범위를 확장하고, 후속으로 필드 단위 drift 체크 또는 OpenAPI 기반 타입 생성을 검토한다.

## 후속 개선 후보

- PostgreSQL `EXPLAIN ANALYZE` 기반 실제 쿼리 플랜 리포트 자동화
- OpenAPI generated client 도입
- 티켓/결제/예약 도메인 이벤트 Outbox 표준화
- 대형 프론트 페이지의 공통 Admin table/form 컴포넌트화
