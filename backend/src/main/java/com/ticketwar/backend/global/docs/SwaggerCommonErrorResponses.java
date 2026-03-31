package com.ticketwar.backend.global.docs;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "잘못된 요청",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = {
                                @ExampleObject(name = "BAD_REQUEST", value = SwaggerExampleValues.BAD_REQUEST),
                                @ExampleObject(name = "VALIDATION_FAILED", value = SwaggerExampleValues.VALIDATION_FAILED)
                        }
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "401",
                description = "인증 필요",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(name = "UNAUTHORIZED", value = SwaggerExampleValues.UNAUTHORIZED)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "403",
                description = "권한 없음",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(name = "FORBIDDEN", value = SwaggerExampleValues.FORBIDDEN)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "대상 없음",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(name = "NOT_FOUND", value = SwaggerExampleValues.NOT_FOUND)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "충돌",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(name = "DUPLICATE_EMAIL", value = SwaggerExampleValues.DUPLICATE_EMAIL)
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "500",
                description = "서버 오류",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(
                                name = "INTERNAL_SERVER_ERROR",
                                value = SwaggerExampleValues.INTERNAL_SERVER_ERROR
                        )
                )
        )
})
public @interface SwaggerCommonErrorResponses {
}
