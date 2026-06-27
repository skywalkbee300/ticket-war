package com.ticketwar.backend.ticket.docs;

import com.ticketwar.backend.ticket.dto.TicketGiftRequestDto;
import com.ticketwar.backend.ticket.dto.TicketListResponseDto;
import com.ticketwar.backend.ticket.dto.TicketResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@Tag(name = "티켓 API", description = "내 발권 티켓 조회 API")
public interface TicketApiDocs {

  @Operation(summary = "내 티켓 목록 조회", description = "발권된 내 티켓 목록과 서명 QR 토큰을 조회합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content =
                @Content(
                    schema = @Schema(implementation = TicketListResponseDto.class),
                    examples = @ExampleObject(value = TicketSwaggerExamples.MY_TICKETS_SUCCESS)))
      })
  ResponseEntity<TicketListResponseDto> getMyTickets(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId);

  @Operation(summary = "내 티켓 상세 조회", description = "특정 티켓 상세와 서명 QR 토큰을 조회합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content =
                @Content(
                    schema = @Schema(implementation = TicketResponseDto.class),
                    examples =
                        @ExampleObject(
                            value =
                                """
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
                                  "qrToken": "ticket-qr-token-example"
                                }
                                """))),
        @ApiResponse(
            responseCode = "403",
            description = "본인 소유 티켓 아님",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "404",
            description = "티켓 없음",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<TicketResponseDto> getMyTicket(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String ticketNumber);

  @Operation(summary = "티켓 선물 요청", description = "받는 사용자 이메일로 티켓 선물 요청을 생성합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "선물 요청 생성 성공",
            content = @Content(schema = @Schema(implementation = TicketResponseDto.class))),
        @ApiResponse(
            responseCode = "403",
            description = "본인 소유 티켓 아님",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "409",
            description = "선물할 수 없는 상태 또는 이미 대기 중",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<TicketResponseDto> giftTicket(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String ticketNumber,
      @Valid @RequestBody TicketGiftRequestDto request);

  @Operation(summary = "티켓 선물 수락", description = "받은 티켓 선물 요청을 수락하고 소유권과 QR을 이전받습니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "선물 수락 성공",
            content = @Content(schema = @Schema(implementation = TicketResponseDto.class))),
        @ApiResponse(
            responseCode = "403",
            description = "받는 사용자 아님",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "409",
            description = "처리할 수 없는 선물 요청",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<TicketResponseDto> acceptGift(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String ticketNumber);

  @Operation(summary = "티켓 선물 거절", description = "받은 티켓 선물 요청을 거절합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "선물 거절 성공",
            content = @Content(schema = @Schema(implementation = TicketResponseDto.class))),
        @ApiResponse(
            responseCode = "403",
            description = "받는 사용자 아님",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "409",
            description = "처리할 수 없는 선물 요청",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<TicketResponseDto> declineGift(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String ticketNumber);

  @Operation(summary = "티켓 선물 회수", description = "수락 전인 티켓 선물 요청을 보낸 사용자가 회수합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "선물 회수 성공",
            content = @Content(schema = @Schema(implementation = TicketResponseDto.class))),
        @ApiResponse(
            responseCode = "403",
            description = "보낸 사용자 아님",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "409",
            description = "처리할 수 없는 선물 요청",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<TicketResponseDto> revokeGift(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String ticketNumber);
}
