package com.ticketwar.backend.payment.docs;

public final class PaymentSwaggerExamples {
  private PaymentSwaggerExamples() {}

  public static final String PAYMENT_ENTRY_SUCCESS =
      """
            {
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "reservationId": 1001,
              "seatId": 101,
              "paymentStatus": "READY",
              "reservationStatus": "PAYMENT_PENDING",
              "seatStatus": "HELD",
              "holdExpiresAt": "2026-04-02T10:30:00+09:00"
            }
            """;

  public static final String PAYMENT_ENTRY_BATCH_SUCCESS =
      """
            {
              "payments": [
                {
                  "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
                  "reservationId": 1001,
                  "seatId": 101,
                  "paymentStatus": "READY",
                  "reservationStatus": "PAYMENT_PENDING",
                  "seatStatus": "HELD",
                  "holdExpiresAt": "2026-04-02T10:30:00+09:00"
                },
                {
                  "paymentRequestId": "pay_1f6f4e2c5b8040a1b3b52aa1f80d9d5f",
                  "reservationId": 1002,
                  "seatId": 102,
                  "paymentStatus": "READY",
                  "reservationStatus": "PAYMENT_PENDING",
                  "seatStatus": "HELD",
                  "holdExpiresAt": "2026-04-02T10:30:00+09:00"
                }
              ]
            }
            """;

  public static final String PAYMENT_REFUNDABLE_LIST =
      """
            {
              "payments": [
                {
                  "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
                  "gameId": 1,
                  "seatId": 101,
                  "refundableUntil": "2026-06-10T17:30:00+09:00",
                  "respondedAt": "2026-06-10T16:15:00+09:00"
                }
              ]
            }
            """;

  public static final String PAYMENT_SUCCESS =
      """
            {
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "paymentStatus": "SUCCESS",
              "reservationStatus": "CONFIRMED",
              "seatStatus": "BOOKED",
              "respondedAt": "2026-04-02T10:28:00+09:00"
            }
            """;

  public static final String PAYMENT_SUCCESS_BATCH =
      """
            {
              "payments": [
                {
                  "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
                  "paymentStatus": "SUCCESS",
                  "reservationStatus": "CONFIRMED",
                  "seatStatus": "BOOKED",
                  "respondedAt": "2026-04-02T10:28:00+09:00"
                },
                {
                  "paymentRequestId": "pay_1f6f4e2c5b8040a1b3b52aa1f80d9d5f",
                  "paymentStatus": "SUCCESS",
                  "reservationStatus": "CONFIRMED",
                  "seatStatus": "BOOKED",
                  "respondedAt": "2026-04-02T10:28:01+09:00"
                }
              ]
            }
            """;

  public static final String PAYMENT_FAILED =
      """
            {
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "paymentStatus": "FAILED",
              "reservationStatus": "FAILED",
              "seatStatus": "AVAILABLE",
              "respondedAt": "2026-04-02T10:28:10+09:00"
            }
            """;

  public static final String PAYMENT_FAILED_BATCH =
      """
            {
              "payments": [
                {
                  "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
                  "paymentStatus": "FAILED",
                  "reservationStatus": "FAILED",
                  "seatStatus": "AVAILABLE",
                  "respondedAt": "2026-04-02T10:28:10+09:00"
                },
                {
                  "paymentRequestId": "pay_1f6f4e2c5b8040a1b3b52aa1f80d9d5f",
                  "paymentStatus": "FAILED",
                  "reservationStatus": "FAILED",
                  "seatStatus": "AVAILABLE",
                  "respondedAt": "2026-04-02T10:28:10+09:00"
                }
              ]
            }
            """;

  public static final String PAYMENT_CANCELLED =
      """
            {
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "paymentStatus": "CANCELLED",
              "reservationStatus": "CANCELLED",
              "seatStatus": "AVAILABLE",
              "respondedAt": "2026-04-05T19:40:00+09:00"
            }
            """;

  public static final String PAYMENT_CANCELLED_BATCH =
      """
            {
              "payments": [
                {
                  "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
                  "paymentStatus": "CANCELLED",
                  "reservationStatus": "CANCELLED",
                  "seatStatus": "AVAILABLE",
                  "respondedAt": "2026-04-05T19:40:00+09:00"
                },
                {
                  "paymentRequestId": "pay_1f6f4e2c5b8040a1b3b52aa1f80d9d5f",
                  "paymentStatus": "CANCELLED",
                  "reservationStatus": "CANCELLED",
                  "seatStatus": "AVAILABLE",
                  "respondedAt": "2026-04-05T19:40:01+09:00"
                }
              ]
            }
            """;

  public static final String HOLD_EXPIRED =
      """
            {
              "type": "urn:ticketwar:error:payment-hold-expired",
              "title": "Conflict",
              "status": 409,
              "detail": "Hold가 만료되어 결제를 진행할 수 없습니다.",
              "instance": "/api/v1/payments/pay_123/success",
              "code": "PAYMENT_HOLD_EXPIRED",
              "traceId": "9b9a8f0a9d1648f0a2bb1d6b5f0db7a3"
            }
            """;

  public static final String PAYMENT_REFUND_DEADLINE_PASSED =
      """
            {
              "type": "urn:ticketwar:error:payment-refund-deadline-passed",
              "title": "Conflict",
              "status": 409,
              "detail": "환불 가능 시간을 지나 취소할 수 없습니다.",
              "instance": "/api/v1/payments/pay_123/cancel",
              "code": "PAYMENT_REFUND_DEADLINE_PASSED",
              "traceId": "30224f7ca78b4f9e81a7c6413cbb656f"
            }
            """;

  public static final String PAYMENT_ALREADY_FINALIZED =
      """
            {
              "type": "urn:ticketwar:error:payment-already-finalized",
              "title": "Conflict",
              "status": 409,
              "detail": "이미 완료된 결제 요청입니다.",
              "instance": "/api/v1/payments/pay_123/success",
              "code": "PAYMENT_ALREADY_FINALIZED",
              "traceId": "6e82bf074bc4459ca7f4a2cc6e4018bb"
            }
            """;

  public static final String PAYMENT_WEBHOOK_SUCCESS =
      """
            {
              "eventId": "evt_20260405_001",
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "eventType": "PAYMENT_SUCCEEDED",
              "applied": true,
              "duplicate": false,
              "ignoredReason": null,
              "paymentStatus": "SUCCESS",
              "reservationStatus": "CONFIRMED",
              "seatStatus": "BOOKED",
              "respondedAt": "2026-04-05T12:35:00+09:00"
            }
            """;

  public static final String PAYMENT_WEBHOOK_DUPLICATE =
      """
            {
              "eventId": "evt_20260405_001",
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "eventType": "PAYMENT_SUCCEEDED",
              "applied": false,
              "duplicate": true,
              "ignoredReason": "DUPLICATE_EVENT",
              "paymentStatus": "SUCCESS",
              "reservationStatus": "CONFIRMED",
              "seatStatus": "BOOKED",
              "respondedAt": "2026-04-05T12:35:00+09:00"
            }
            """;

  public static final String PAYMENT_WEBHOOK_INVALID_SIGNATURE =
      """
            {
              "type": "urn:ticketwar:error:payment-webhook-invalid-signature",
              "title": "Unauthorized",
              "status": 401,
              "detail": "웹훅 서명이 유효하지 않습니다.",
              "instance": "/api/v1/payments/webhook",
              "code": "PAYMENT_WEBHOOK_INVALID_SIGNATURE",
              "traceId": "3f8ca5f3dd3745a7bc542ebaf9156fbe"
            }
            """;

  public static final String PAYMENT_WEBHOOK_INVALID_EVENT =
      """
            {
              "type": "urn:ticketwar:error:payment-webhook-invalid-event",
              "title": "Bad Request",
              "status": 400,
              "detail": "유효하지 않은 웹훅 이벤트입니다.",
              "instance": "/api/v1/payments/webhook",
              "code": "PAYMENT_WEBHOOK_INVALID_EVENT",
              "traceId": "f9b8336973854d44b64c019f15709fca"
            }
            """;
}
