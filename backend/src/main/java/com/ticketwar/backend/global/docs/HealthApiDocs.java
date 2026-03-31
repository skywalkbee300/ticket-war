package com.ticketwar.backend.global.docs;

import com.ticketwar.backend.global.dto.HealthResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

@Tag(name = "시스템 API", description = "헬스 체크 등 시스템 상태 확인 API")
public interface HealthApiDocs {

    @Operation(summary = "헬스 체크", description = "서버 상태를 확인합니다.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "정상 응답",
                    content = @Content(
                            schema = @Schema(implementation = HealthResponseDto.class),
                            examples = @ExampleObject(value = HealthSwaggerExamples.HEALTH_SUCCESS)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(
                                    name = "서버 오류",
                                    value = HealthSwaggerExamples.INTERNAL_SERVER_ERROR
                            )
                    )
            )
    })
    ResponseEntity<HealthResponseDto> health();
}
