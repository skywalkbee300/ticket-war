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
                        examples = @ExampleObject(
                                name = "BAD_REQUEST",
                                value = "{\"success\":false,\"code\":\"COMMON_400_1\",\"message\":\"잘못된 요청입니다.\",\"data\":null}"
                        )
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "401",
                description = "인증 필요",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(
                                name = "UNAUTHORIZED",
                                value = "{\"success\":false,\"code\":\"COMMON_401_1\",\"message\":\"인증이 필요합니다.\",\"data\":null}"
                        )
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "403",
                description = "권한 없음",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(
                                name = "FORBIDDEN",
                                value = "{\"success\":false,\"code\":\"COMMON_403_1\",\"message\":\"접근 권한이 없습니다.\",\"data\":null}"
                        )
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "대상 없음",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(
                                name = "NOT_FOUND",
                                value = "{\"success\":false,\"code\":\"COMMON_404_1\",\"message\":\"요청한 대상을 찾을 수 없습니다.\",\"data\":null}"
                        )
                )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "500",
                description = "서버 오류",
                content = @Content(
                        schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                        examples = @ExampleObject(
                                name = "INTERNAL_SERVER_ERROR",
                                value = "{\"success\":false,\"code\":\"COMMON_500_1\",\"message\":\"서버 내부 오류가 발생했습니다.\",\"data\":null}"
                        )
                )
        )
})
public @interface SwaggerCommonErrorResponses {
}
