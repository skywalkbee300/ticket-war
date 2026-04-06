package com.ticketwar.backend.reservation.docs;

public final class ReservationSwaggerExamples {
  private ReservationSwaggerExamples() {}

  public static final String HOLD_SUCCESS =
      """
            {
              "reservationId": 1001,
              "gameId": 1,
              "seatId": 101,
              "seatStatus": "HELD",
              "holdExpiresAt": "2026-04-02T10:30:00+09:00"
            }
            """;

  public static final String HOLD_BATCH_SUCCESS =
      """
            {
              "gameId": 1,
              "holds": [
                {
                  "reservationId": 1001,
                  "gameId": 1,
                  "seatId": 101,
                  "seatStatus": "HELD",
                  "holdExpiresAt": "2026-04-02T10:30:00+09:00"
                },
                {
                  "reservationId": 1002,
                  "gameId": 1,
                  "seatId": 102,
                  "seatStatus": "HELD",
                  "holdExpiresAt": "2026-04-02T10:30:00+09:00"
                }
              ]
            }
            """;

  public static final String HOLD_LIMIT_EXCEEDED =
      """
            {
              "type": "urn:ticketwar:error:reservation-hold-limit-exceeded",
              "title": "Conflict",
              "status": 409,
              "detail": "선점 가능한 좌석 수를 초과했습니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "RESERVATION_HOLD_LIMIT_EXCEEDED",
              "traceId": "2d3a8b8d82d648dca8f7c71b4e7b1257"
            }
            """;

  public static final String BOOKING_NOT_OPEN =
      """
            {
              "type": "urn:ticketwar:error:reservation-booking-not-open",
              "title": "Conflict",
              "status": 409,
              "detail": "아직 예매 오픈 시간이 아닙니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "RESERVATION_BOOKING_NOT_OPEN",
              "traceId": "be08903f9d8e41f6bd5c02a7d2360d81"
            }
            """;

  public static final String BOOKING_CLOSED =
      """
            {
              "type": "urn:ticketwar:error:reservation-booking-closed",
              "title": "Conflict",
              "status": 409,
              "detail": "예매 마감 시간이 지나 요청을 처리할 수 없습니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "RESERVATION_BOOKING_CLOSED",
              "traceId": "f6b273445ddc4e4d9cb63961bb96f1be"
            }
            """;

  public static final String PURCHASE_LIMIT_EXCEEDED =
      """
            {
              "type": "urn:ticketwar:error:reservation-purchase-limit-exceeded",
              "title": "Conflict",
              "status": 409,
              "detail": "해당 경기의 최대 예매 가능 수량을 초과했습니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "RESERVATION_PURCHASE_LIMIT_EXCEEDED",
              "traceId": "ea8e9a10f7c74f19a4ff198d48a8d691"
            }
            """;

  public static final String SEAT_ALREADY_HELD =
      """
            {
              "type": "urn:ticketwar:error:reservation-seat-already-held",
              "title": "Conflict",
              "status": 409,
              "detail": "이미 다른 사용자가 선점한 좌석입니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "RESERVATION_SEAT_ALREADY_HELD",
              "traceId": "5dddf1fb0c274b4bad40a6847736933f"
            }
            """;

  public static final String SEAT_ALREADY_BOOKED =
      """
            {
              "type": "urn:ticketwar:error:reservation-seat-already-booked",
              "title": "Conflict",
              "status": 409,
              "detail": "이미 예약 확정된 좌석입니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "RESERVATION_SEAT_ALREADY_BOOKED",
              "traceId": "8d5c58edce65497ca8e77f8336ef9312"
            }
            """;

  public static final String SEAT_NOT_FOUND =
      """
            {
              "type": "urn:ticketwar:error:reservation-seat-not-found",
              "title": "Not Found",
              "status": 404,
              "detail": "좌석을 찾을 수 없습니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "RESERVATION_SEAT_NOT_FOUND",
              "traceId": "d2d53a4b95f64d53a9b4b0e75e6f73df"
            }
            """;

  public static final String UNAUTHORIZED =
      """
            {
              "type": "urn:ticketwar:error:common-unauthorized",
              "title": "Unauthorized",
              "status": 401,
              "detail": "인증이 필요합니다.",
              "instance": "/api/v1/reservations/hold",
              "code": "COMMON_UNAUTHORIZED",
              "traceId": "53f7ce5aa7dd4d0c8de3e2b41f61fd7b"
            }
            """;

  public static final String RELEASE_HOLD_NOT_OWNED =
      """
            {
              "type": "urn:ticketwar:error:reservation-not-owned",
              "title": "Forbidden",
              "status": 403,
              "detail": "본인 예약만 해제할 수 있습니다.",
              "instance": "/api/v1/reservations/1001/hold",
              "code": "RESERVATION_NOT_OWNED",
              "traceId": "74f7ce5aa7dd4d0c8de3e2b41f61fd7b"
            }
            """;

  public static final String RELEASE_HOLD_NOT_FOUND =
      """
            {
              "type": "urn:ticketwar:error:reservation-not-found",
              "title": "Not Found",
              "status": 404,
              "detail": "예약을 찾을 수 없습니다.",
              "instance": "/api/v1/reservations/1001/hold",
              "code": "RESERVATION_NOT_FOUND",
              "traceId": "51f7ce5aa7dd4d0c8de3e2b41f61fd7b"
            }
            """;

  public static final String RELEASE_HOLD_NOT_CANCELLABLE =
      """
            {
              "type": "urn:ticketwar:error:reservation-not-cancellable",
              "title": "Conflict",
              "status": 409,
              "detail": "현재 해제할 수 없는 예약 상태입니다.",
              "instance": "/api/v1/reservations/1001/hold",
              "code": "RESERVATION_NOT_CANCELLABLE",
              "traceId": "31f7ce5aa7dd4d0c8de3e2b41f61fd7b"
            }
            """;

  public static final String RELEASE_HOLD_DEADLINE_PASSED =
      """
            {
              "type": "urn:ticketwar:error:reservation-cancellation-deadline-passed",
              "title": "Conflict",
              "status": 409,
              "detail": "취소 가능 시간을 지나 예약을 해제할 수 없습니다.",
              "instance": "/api/v1/reservations/1001/hold",
              "code": "RESERVATION_CANCELLATION_DEADLINE_PASSED",
              "traceId": "b85b3feca8b94697af7cb810bf3b0c23"
            }
            """;

  public static final String ADMIN_FORCE_RELEASE_SUCCESS =
      """
            {
              "adminId": 1,
              "reservationId": 1001,
              "gameId": 1,
              "seatId": 101,
              "reservationStatus": "FAILED",
              "seatStatus": "AVAILABLE",
              "reason": "결제 실패로 인한 좌석 복구",
              "executedAt": "2026-04-05T12:40:00+09:00"
            }
            """;

  public static final String ADMIN_FORCE_RELEASE_FORBIDDEN =
      """
            {
              "type": "urn:ticketwar:error:common-forbidden",
              "title": "Forbidden",
              "status": 403,
              "detail": "접근 권한이 없습니다.",
              "instance": "/api/v1/admin/reservations/1001/force-release",
              "code": "COMMON_FORBIDDEN",
              "traceId": "ad8d0ef680764746a2a6c62ff761e393"
            }
            """;

  public static final String ADMIN_FORCE_RELEASE_NOT_CANCELLABLE =
      """
            {
              "type": "urn:ticketwar:error:reservation-not-cancellable",
              "title": "Conflict",
              "status": 409,
              "detail": "현재 해제할 수 없는 예약 상태입니다.",
              "instance": "/api/v1/admin/reservations/1001/force-release",
              "code": "RESERVATION_NOT_CANCELLABLE",
              "traceId": "d59a20de31c64f5bb4eb17d4cf817676"
            }
            """;

  public static final String ADMIN_POLICY_GET_SUCCESS =
      """
            {
              "stadiumName": "잠실 야구장",
              "maxTicketsPerUserPerGame": 2,
              "openMinutesBeforeGame": 10080,
              "closeMinutesBeforeGame": 10,
              "cancellationDeadlineMinutesBeforeGame": 30,
              "policySource": "DEFAULT",
              "updatedBy": null,
              "updatedAt": null
            }
            """;

  public static final String ADMIN_POLICY_UPSERT_SUCCESS =
      """
            {
              "stadiumName": "잠실 야구장",
              "maxTicketsPerUserPerGame": 3,
              "openMinutesBeforeGame": 20160,
              "closeMinutesBeforeGame": 20,
              "cancellationDeadlineMinutesBeforeGame": 40,
              "policySource": "STADIUM_OVERRIDE",
              "updatedBy": 1,
              "updatedAt": "2026-04-05T20:50:00+09:00"
            }
            """;

  public static final String ADMIN_POLICY_INVALID_WINDOW =
      """
            {
              "type": "urn:ticketwar:error:common-invalid-request",
              "title": "Bad Request",
              "status": 400,
              "detail": "예매 오픈 시점은 예매 마감 시점보다 앞서야 합니다.",
              "instance": "/api/v1/admin/reservation-policies/stadium",
              "code": "COMMON_INVALID_REQUEST",
              "traceId": "ecf40af3a20c4c709642c745bc362fbe"
            }
            """;

  public static final String ADMIN_POLICY_STADIUM_NOT_FOUND =
      """
            {
              "type": "urn:ticketwar:error:common-not-found",
              "title": "Not Found",
              "status": 404,
              "detail": "등록된 경기장 정보를 찾을 수 없습니다.",
              "instance": "/api/v1/admin/reservation-policies/stadium",
              "code": "COMMON_NOT_FOUND",
              "traceId": "513f43d49b2e4b4b811b13f327d24b6a"
            }
            """;
}
