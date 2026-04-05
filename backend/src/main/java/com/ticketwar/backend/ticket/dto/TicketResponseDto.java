package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record TicketResponseDto(
    @Schema(description = "티켓 번호", example = "tk_0d1f74572f4f4d5ba6ea0ec63a6f8f31")
        String ticketNumber,
    @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "구장명", example = "잠실야구장") String stadiumName,
    @Schema(description = "홈팀", example = "두산") String homeTeam,
    @Schema(description = "원정팀", example = "LG") String awayTeam,
    @Schema(description = "경기 시작 시각", example = "2026-05-10T18:30:00+09:00")
        OffsetDateTime startsAt,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "구역", example = "R") String section,
    @Schema(description = "열", example = "A") String rowLabel,
    @Schema(description = "좌석 번호", example = "12") Integer seatNumber,
    @Schema(description = "티켓 상태", example = "ISSUED") String status,
    @Schema(description = "발권 시각", example = "2026-05-10T18:20:00+09:00") OffsetDateTime issuedAt,
    @Schema(description = "검표 시각", example = "2026-05-10T18:28:00+09:00")
        OffsetDateTime checkedInAt,
    @Schema(description = "서명 QR 토큰", example = "eyJ2IjoxLCJ0biI6InRrX2FiYyIsIm4iOiJu...")
        String qrToken) {}
