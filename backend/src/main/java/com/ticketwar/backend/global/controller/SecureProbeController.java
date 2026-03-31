package com.ticketwar.backend.global.controller;

import com.ticketwar.backend.global.docs.SwaggerCommonErrorResponses;
import com.ticketwar.backend.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class SecureProbeController {

    @GetMapping("/secure/probe")
    @Operation(summary = "보호 API 프로브", description = "인증이 필요한 API 동작을 확인합니다.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "정상 응답",
                    content = @Content(
                            schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                            examples = @ExampleObject(
                                    value = "{\"success\":true,\"code\":\"SUCCESS\",\"message\":\"요청이 정상 처리되었습니다.\",\"data\":{\"message\":\"authenticated\"}}"
                            )
                    )
            )
    })
    @SwaggerCommonErrorResponses
    public ApiResponse<Map<String, String>> secureProbe() {
        return ApiResponse.success(Map.of("message", "authenticated"));
    }
}
