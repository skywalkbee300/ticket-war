# 보안/운영 거버넌스 v1

## 목적

운영자 권한 분리, 감사로그 조회, 에러 UX 표준화, 시크릿 주입/마스킹 기준을 한 곳에 정리합니다.

## 관리자 역할 기준

| 역할 | 접근 범위 |
| --- | --- |
| `ADMIN` | 모든 관리자 기능 접근 가능한 상위 관리자 |
| `OPS_ADMIN` | 운영 수동조치 콘솔, 운영 감사로그 |
| `POLICY_ADMIN` | 경기/좌석 운영 관리, 예매 정책 관리 |
| `GATE_ADMIN` | 티켓 검표 콘솔 |

## 운영 감사로그 기준

운영자가 실행하는 수동 복구성 조치는 `admin_audit_logs`에 기록합니다.

필수 필드:

- `actor`: 조치 수행자 역할과 ID
- `action`: 조치 유형
- `target`: 조치 대상
- `reason`: 운영자 입력 사유
- `traceId`: 요청 추적 ID
- `createdAt`: 기록 생성 시각

v1 기록 대상:

- 예약 강제해제: `ADMIN_RESERVATION_FORCE_RELEASE`
- 관리자 결제 취소/환불: `ADMIN_PAYMENT_CANCELLED`, `ADMIN_REFUND_COMPENSATION`

## 에러 UX 표준

프론트엔드는 `shared/api/errors.ts`의 에러코드 매핑을 우선 사용합니다.

우선순위:

1. 필드 검증 오류 메시지
2. 공통 에러코드 매핑 메시지
3. 서버 `detail`
4. 서버 `message`
5. HTTP 상태별 기본 폴백

화면별 특수 문구를 추가해야 할 경우 먼저 공통 매핑 테이블에 등록하고, 화면에서는 `getApiErrorMessage`를 사용합니다.

## 시크릿 주입 규칙

- 운영 프로파일에서는 placeholder 값(`change-this*`)을 사용하지 않습니다.
- 운영 시크릿은 환경 변수 또는 시크릿 매니저에서 주입합니다.
- `.env`, 키 파일, 토큰, 인증서 원문은 커밋하지 않습니다.
- 필수 운영 시크릿:
  - `JWT_SECRET`
  - `TRAFFIC_QUEUE_TOKEN_SECRET`
  - `PAYMENT_WEBHOOK_SECRET`
  - `PAYMENT_CHECKOUT_TOKEN_SECRET`
  - `TICKET_QR_SECRET`
  - CAPTCHA 사용 시 `TRAFFIC_CAPTCHA_SECRET`

## 민감정보 마스킹 기준

로그와 에러 응답에는 아래 값의 원문을 남기지 않습니다.

- `Authorization` / `Bearer` 토큰
- `secret`, `token`, `password` 키-값
- 결제 웹훅 서명 원문
- QR 서명 토큰 원문

운영 장애 분석에 필요한 식별자는 `traceId`, `paymentRequestId`, `reservationId`, `ticketNumber`처럼 재발급 가능한 ID만 사용합니다.
