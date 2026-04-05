package com.ticketwar.backend.reservation.docs;

import com.ticketwar.backend.reservation.dto.AdminForceReleaseRequestDto;
import com.ticketwar.backend.reservation.dto.AdminForceReleaseResponseDto;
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
import org.springframework.web.bind.annotation.PathVariable;

@Tag(name = "예약 운영 API", description = "운영자 수동 복구용 API")
public interface ReservationAdminApiDocs {

  @Operation(summary = "예약 강제해제", description = "운영자가 꼬인 HOLD/PAYMENT_PENDING 예약을 즉시 해제합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "강제해제 성공",
            content =
                @Content(
                    schema = @Schema(implementation = AdminForceReleaseResponseDto.class),
                    examples =
                        @ExampleObject(
                            value = ReservationSwaggerExamples.ADMIN_FORCE_RELEASE_SUCCESS))),
        @ApiResponse(
            responseCode = "401",
            description = "인증 필요",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ReservationSwaggerExamples.UNAUTHORIZED))),
        @ApiResponse(
            responseCode = "403",
            description = "관리자 권한 없음",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = ReservationSwaggerExamples.ADMIN_FORCE_RELEASE_FORBIDDEN))),
        @ApiResponse(
            responseCode = "409",
            description = "강제해제 불가 상태",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value =
                                ReservationSwaggerExamples.ADMIN_FORCE_RELEASE_NOT_CANCELLABLE)))
      })
  ResponseEntity<AdminForceReleaseResponseDto> forceRelease(
      @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
      @Parameter(hidden = true) Authentication authentication,
      @Parameter(description = "예약 ID", required = true, example = "1001") @PathVariable
          Long reservationId,
      @Valid AdminForceReleaseRequestDto request);
}
