package com.ticketwar.backend.global.controller;

import com.ticketwar.backend.global.docs.SwaggerCommonErrorResponses;
import com.ticketwar.backend.global.docs.SwaggerExampleValues;
import com.ticketwar.backend.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class SecureProbeController {

    @GetMapping("/secure/probe")
    @Operation(
            summary = "보호 API 프로브",
            description = "JWT 인증이 필요한 엔드포인트 동작을 확인합니다.",
            security = {@SecurityRequirement(name = "bearerAuth")}
    )
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Success response",
                    content = @Content(
                            schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                            examples = @ExampleObject(value = SwaggerExampleValues.SECURE_PROBE_SUCCESS)
                    )
            )
    })
    @SwaggerCommonErrorResponses
    public ResponseEntity<ApiResponse<Map<String, String>>> secureProbe() {
        return ResponseEntity.ok(ApiResponse.success(Map.of("message", "authenticated")));
    }
}
