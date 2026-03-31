package com.ticketwar.backend.global.docs;

import com.ticketwar.backend.global.dto.SecureProbeResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

@Tag(name = "시스템 API", description = "인증 보호 엔드포인트 동작 확인 API")
public interface SecureProbeApiDocs {

    @Operation(
            summary = "보호 API 프로브",
            description = "JWT 인증이 필요한 엔드포인트 동작을 확인합니다.",
            security = {@SecurityRequirement(name = "bearerAuth")}
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "정상 응답",
                    content = @Content(
                            schema = @Schema(implementation = SecureProbeResponseDto.class),
                            examples = @ExampleObject(value = SecureProbeSwaggerExamples.SECURE_PROBE_SUCCESS)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "인증 필요",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(name = "인증 필요", value = SecureProbeSwaggerExamples.UNAUTHORIZED)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "권한 없음",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(name = "권한 없음", value = SecureProbeSwaggerExamples.FORBIDDEN)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(
                                    name = "서버 오류",
                                    value = SecureProbeSwaggerExamples.INTERNAL_SERVER_ERROR
                            )
                    )
            )
    })
    ResponseEntity<SecureProbeResponseDto> secureProbe();
}
