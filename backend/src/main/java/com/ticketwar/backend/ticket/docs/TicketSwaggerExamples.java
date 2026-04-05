package com.ticketwar.backend.ticket.docs;

public final class TicketSwaggerExamples {
  private TicketSwaggerExamples() {}

  public static final String MY_TICKETS_SUCCESS =
      """
            {
              "tickets": [
                {
                  "ticketNumber": "tk_0d1f74572f4f4d5ba6ea0ec63a6f8f31",
                  "paymentRequestId": "pay_8e6a5f594afc4f2f8af72a721c5f9dc9",
                  "gameId": 1,
                  "stadiumName": "잠실야구장",
                  "homeTeam": "두산",
                  "awayTeam": "LG",
                  "startsAt": "2026-05-10T18:30:00+09:00",
                  "seatId": 101,
                  "section": "R",
                  "rowLabel": "A",
                  "seatNumber": 12,
                  "status": "ISSUED",
                  "issuedAt": "2026-05-10T18:20:00+09:00",
                  "checkedInAt": null,
                  "qrToken": "eyJ2IjoxLCJ0biI6InRrXzBkMWY3NDU3MmY0ZjRkNWJhNmVhMGVjNjNhNmY4ZjMxIiwibiI6Ijk4NWRmMjM0NDY2NzQ2YjI4ODg4NmFlNmM2YzY0YmVlIn0.y6mJysR5uQ3HkUAsTd-9J7mQpG8S6Ld6uJ2SPKQF7q8"
                }
              ]
            }
            """;

  public static final String VERIFY_SUCCESS =
      """
            {
              "ticketNumber": "tk_0d1f74572f4f4d5ba6ea0ec63a6f8f31",
              "verified": true,
              "status": "CHECKED_IN",
              "gameId": 1,
              "seatId": 101,
              "gate": "GATE-A",
              "checkedInAt": "2026-05-10T18:28:00+09:00"
            }
            """;

  public static final String VERIFY_ALREADY_CHECKED_IN =
      """
            {
              "type": "urn:ticketwar:error:ticket-already-checked-in",
              "title": "Conflict",
              "status": 409,
              "detail": "이미 검표 완료된 티켓입니다.",
              "instance": "/api/v1/admin/tickets/verify",
              "code": "TICKET_ALREADY_CHECKED_IN",
              "traceId": "1b4f2e77df46461b99a44df06f7cd9b7"
            }
            """;

  public static final String VERIFY_INVALID_QR =
      """
            {
              "type": "urn:ticketwar:error:ticket-qr-invalid",
              "title": "Bad Request",
              "status": 400,
              "detail": "유효하지 않은 QR 토큰입니다.",
              "instance": "/api/v1/admin/tickets/verify",
              "code": "TICKET_QR_INVALID",
              "traceId": "63ce4b0e0d2f49c8bde6f9fd8662f1bb"
            }
            """;
}
