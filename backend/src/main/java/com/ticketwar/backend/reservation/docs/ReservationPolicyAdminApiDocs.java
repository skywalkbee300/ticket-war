package com.ticketwar.backend.reservation.docs;

import com.ticketwar.backend.reservation.dto.AdminStadiumPolicyResponseDto;
import com.ticketwar.backend.reservation.dto.AdminUpsertStadiumPolicyRequestDto;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "예약 정책 운영 API", description = "운영자용 경기장 예약 정책 조회/수정 API")
public interface ReservationPolicyAdminApiDocs {

  @Operation(
      summary = "경기장 예약 정책 조회",
      description = "해당 경기장의 현재 적용 정책(override 우선, 없으면 기본값)을 조회합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content =
                @Content(
                    schema = @Schema(implementation = AdminStadiumPolicyResponseDto.class),
                    examples =
                        @ExampleObject(
                            value = ReservationSwaggerExamples.ADMIN_POLICY_GET_SUCCESS))),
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
            responseCode = "404",
            description = "경기장 미존재",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = ReservationSwaggerExamples.ADMIN_POLICY_STADIUM_NOT_FOUND)))
      })
  ResponseEntity<AdminStadiumPolicyResponseDto> getPolicyByStadium(
      @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
      @Parameter(hidden = true) Authentication authentication,
      @RequestParam String stadiumName);

  @Operation(summary = "경기장 예약 정책 등록/수정", description = "해당 경기장 예약 정책 override를 등록하거나 수정합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "등록/수정 성공",
            content =
                @Content(
                    schema = @Schema(implementation = AdminStadiumPolicyResponseDto.class),
                    examples =
                        @ExampleObject(
                            value = ReservationSwaggerExamples.ADMIN_POLICY_UPSERT_SUCCESS))),
        @ApiResponse(
            responseCode = "400",
            description = "잘못된 정책 값",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = ReservationSwaggerExamples.ADMIN_POLICY_INVALID_WINDOW))),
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
            responseCode = "404",
            description = "경기장 미존재",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = ReservationSwaggerExamples.ADMIN_POLICY_STADIUM_NOT_FOUND)))
      })
  ResponseEntity<AdminStadiumPolicyResponseDto> upsertPolicyByStadium(
      @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
      @Parameter(hidden = true) Authentication authentication,
      @Valid @RequestBody AdminUpsertStadiumPolicyRequestDto request);
}
