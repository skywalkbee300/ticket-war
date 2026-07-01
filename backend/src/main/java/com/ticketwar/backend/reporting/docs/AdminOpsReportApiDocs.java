package com.ticketwar.backend.reporting.docs;

import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.reporting.dto.AdminOpsReportResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.OffsetDateTime;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

@Tag(name = "관리자 운영 리포트 API", description = "경기/채널/좌석 등급 기준 운영 통계와 정산 리포트를 조회합니다.")
public interface AdminOpsReportApiDocs {

  @Operation(summary = "운영 통계/정산 리포트 조회", description = "경기별 매출, 채널별 판매량, 환불액, 좌석 등급별 판매율을 조회합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "운영 리포트 조회 성공",
            content = @Content(schema = @Schema(implementation = AdminOpsReportResponseDto.class))),
        @ApiResponse(
            responseCode = "403",
            description = "운영 리포트 조회 권한 없음",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<AdminOpsReportResponseDto> getReport(
      @Parameter(hidden = true) Authentication authentication,
      OffsetDateTime from,
      OffsetDateTime to,
      GameStatus status);
}
