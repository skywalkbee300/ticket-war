package com.ticketwar.backend.reservation.docs;

import com.ticketwar.backend.reservation.dto.HoldSeatRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatResponseDto;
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

@Tag(name = "예약 Hold API", description = "좌석 임시 선점(Hold) 관련 API")
public interface ReservationApiDocs {

  @Operation(summary = "좌석 Hold", description = "좌석을 임시 선점하고 만료 시간을 반환합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Hold 성공",
            content =
                @Content(
                    schema = @Schema(implementation = HoldSeatResponseDto.class),
                    examples = @ExampleObject(value = ReservationSwaggerExamples.HOLD_SUCCESS))),
        @ApiResponse(
            responseCode = "401",
            description = "인증 필요",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ReservationSwaggerExamples.UNAUTHORIZED))),
        @ApiResponse(
            responseCode = "404",
            description = "좌석 없음",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ReservationSwaggerExamples.SEAT_NOT_FOUND))),
        @ApiResponse(
            responseCode = "409",
            description = "선점 충돌 또는 제한 초과",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = {
                      @ExampleObject(
                          name = "이미 선점됨",
                          value = ReservationSwaggerExamples.SEAT_ALREADY_HELD),
                      @ExampleObject(
                          name = "이미 예약됨",
                          value = ReservationSwaggerExamples.SEAT_ALREADY_BOOKED),
                      @ExampleObject(
                          name = "선점 수 제한",
                          value = ReservationSwaggerExamples.HOLD_LIMIT_EXCEEDED),
                      @ExampleObject(
                          name = "경기별 매수 제한",
                          value = ReservationSwaggerExamples.PURCHASE_LIMIT_EXCEEDED),
                      @ExampleObject(
                          name = "오픈 전",
                          value = ReservationSwaggerExamples.BOOKING_NOT_OPEN),
                      @ExampleObject(
                          name = "마감 후",
                          value = ReservationSwaggerExamples.BOOKING_CLOSED)
                    }))
      })
  ResponseEntity<HoldSeatResponseDto> hold(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @Valid HoldSeatRequestDto request);

  @Operation(summary = "Hold 해제", description = "본인이 Hold 중인 예약을 즉시 해제합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "204", description = "Hold 해제 성공"),
        @ApiResponse(
            responseCode = "401",
            description = "인증 필요",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ReservationSwaggerExamples.UNAUTHORIZED))),
        @ApiResponse(
            responseCode = "403",
            description = "예약 소유자 아님",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(value = ReservationSwaggerExamples.RELEASE_HOLD_NOT_OWNED))),
        @ApiResponse(
            responseCode = "404",
            description = "예약 없음",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(value = ReservationSwaggerExamples.RELEASE_HOLD_NOT_FOUND))),
        @ApiResponse(
            responseCode = "409",
            description = "해제 불가능 상태",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = {
                      @ExampleObject(
                          name = "상태 불일치",
                          value = ReservationSwaggerExamples.RELEASE_HOLD_NOT_CANCELLABLE),
                      @ExampleObject(
                          name = "취소 기한 초과",
                          value = ReservationSwaggerExamples.RELEASE_HOLD_DEADLINE_PASSED)
                    }))
      })
  ResponseEntity<Void> releaseHold(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @Parameter(description = "예약 ID", required = true, example = "1001") @PathVariable
          Long reservationId);
}
