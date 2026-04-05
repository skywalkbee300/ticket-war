# 운영 수동복구 Runbook v1

## 목적

결제/웹훅 장애 등으로 좌석이 `HELD`에 고정되거나 예약이 비정상 상태로 남았을 때,
운영자가 코드 수정 없이 즉시 복구한다.

## 적용 대상

- 예약 상태: `HOLDING`, `PAYMENT_PENDING`
- 좌석 상태: `HELD`
- API: `POST /api/v1/admin/reservations/{reservationId}/force-release`

## 사전 조건

- 관리자 토큰(`ROLE_ADMIN`) 보유
- 강제해제 사유 작성(필수)

## 1. 장애 징후 확인

1. 사용자 제보 또는 모니터링에서 결제 실패 후 좌석이 계속 점유되는지 확인
2. 대상 예약 ID/좌석 ID/경기 ID를 수집
3. 해당 예약 상태가 `HOLDING` 또는 `PAYMENT_PENDING`인지 확인
4. 좌석 상태가 `HELD`인지 확인

## 2. 수동 강제해제 실행

```bash
curl -X POST "https://<api-host>/api/v1/admin/reservations/<reservationId>/force-release" \
  -H "Authorization: Bearer <admin-access-token>" \
  -H "Content-Type: application/json" \
  -d '{
    "reason": "결제 실패로 인한 좌석 복구"
  }'
```

## 3. 결과 검증

1. 응답 코드 `200` 확인
2. 응답 필드 확인
   - `reservationStatus`: `CANCELLED`(HOLDING) 또는 `FAILED`(PAYMENT_PENDING)
   - `seatStatus`: `AVAILABLE`
3. 좌석 조회 API에서 해당 좌석이 재선점 가능 상태인지 확인
4. 재발 여부(동일 좌석 반복) 모니터링

## 4. 기록 및 공지

1. 운영 기록에 아래 항목 남김
   - `adminId`, `reservationId`, `gameId`, `seatId`, `reason`, `executedAt`, `traceId`
2. 사용자 영향이 있었으면 공지 템플릿으로 안내
3. 재발 시 원인 유형(DB/Redis/웹훅/PG) 분류 후 후속 이슈 생성

## 실패 시 대응

- `401`: 토큰 만료 또는 인증 누락 -> 관리자 재로그인 후 재시도
- `403`: 관리자 권한 없음 -> 올바른 운영자 계정으로 재시도
- `409`: 이미 확정/취소된 예약 등 대상 불일치 -> 다른 예약 ID 확인
- `404`: 예약 ID 없음 -> 입력값 재확인

---

## 5. 결제 취소/환불 수동 보상 (v1)

결제는 성공했으나 상태 동기화 지연/웹훅 누락으로 좌석 복구가 필요한 경우 사용합니다.

- API: `POST /api/v1/admin/payments/{paymentRequestId}/cancel`
- 배치 API: `POST /api/v1/admin/payments/cancel/batch`
- 사유(`reason`)는 필수입니다.

```bash
curl -X POST "https://<api-host>/api/v1/admin/payments/<paymentRequestId>/cancel" \
  -H "Authorization: Bearer <admin-access-token>" \
  -H "Content-Type: application/json" \
  -d '{
    "reason": "웹훅 누락으로 인한 수동 환불 보상"
  }'
```

검증 포인트:

1. 응답 코드 `200`
2. `paymentStatus=CANCELLED`, `reservationStatus=CANCELLED`, `seatStatus=AVAILABLE`
3. 감사 로그(`Payment audit`)에 `action=ADMIN_REFUND_COMPENSATION` 또는 `ADMIN_PAYMENT_CANCELLED` 기록
