package com.ticketwar.backend.ticket.docs;

import com.ticketwar.backend.ticket.dto.TicketVerifyRequestDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@Tag(name = "티켓 검표 운영 API", description = "운영자 QR 검증/검표 API")
public interface TicketAdminApiDocs {

  @Operation(summary = "QR 검증 및 검표", description = "QR 서명을 검증하고 티켓을 검표 처리합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "검표 성공",
            content =
                @Content(
                    schema = @Schema(implementation = TicketVerifyResponseDto.class),
                    examples = @ExampleObject(value = TicketSwaggerExamples.VERIFY_SUCCESS))),
        @ApiResponse(
            responseCode = "400",
            description = "유효하지 않은 QR",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = TicketSwaggerExamples.VERIFY_INVALID_QR))),
        @ApiResponse(
            responseCode = "409",
            description = "이미 검표되었거나 취소된 티켓",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(value = TicketSwaggerExamples.VERIFY_ALREADY_CHECKED_IN)))
      })
  ResponseEntity<TicketVerifyResponseDto> verifyAndCheckIn(
      @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
      @Parameter(hidden = true) Authentication authentication,
      @Valid TicketVerifyRequestDto request);
}
