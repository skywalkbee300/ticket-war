package com.ticketwar.backend.payment.docs;

public final class PaymentSwaggerExamples {
    private PaymentSwaggerExamples() {
    }

    public static final String PAYMENT_ENTRY_SUCCESS = """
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

    public static final String PAYMENT_SUCCESS = """
            {
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "paymentStatus": "SUCCESS",
              "reservationStatus": "CONFIRMED",
              "seatStatus": "BOOKED",
              "respondedAt": "2026-04-02T10:28:00+09:00"
            }
            """;

    public static final String PAYMENT_FAILED = """
            {
              "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
              "paymentStatus": "FAILED",
              "reservationStatus": "FAILED",
              "seatStatus": "AVAILABLE",
              "respondedAt": "2026-04-02T10:28:10+09:00"
            }
            """;

    public static final String HOLD_EXPIRED = """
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

    public static final String PAYMENT_ALREADY_FINALIZED = """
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
}
