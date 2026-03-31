package com.ticketwar.backend.auth.docs;

import com.ticketwar.backend.auth.dto.LoginRequestDto;
import com.ticketwar.backend.auth.dto.LoginResponseDto;
import com.ticketwar.backend.auth.dto.SignupRequestDto;
import com.ticketwar.backend.auth.dto.SignupResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

@Tag(name = "인증 API", description = "회원가입, 로그인 등 인증 관련 API")
public interface AuthApiDocs {

    @Operation(summary = "회원가입", description = "신규 사용자를 생성하고 기본 권한(USER)으로 등록합니다.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "회원가입 성공",
                    content = @Content(
                            schema = @Schema(implementation = SignupResponseDto.class),
                            examples = @ExampleObject(value = AuthSwaggerExamples.SIGNUP_SUCCESS)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "잘못된 요청",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "잘못된 요청", value = AuthSwaggerExamples.BAD_REQUEST),
                                    @ExampleObject(name = "검증 실패", value = AuthSwaggerExamples.VALIDATION_FAILED)
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "충돌",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(name = "중복 이메일", value = AuthSwaggerExamples.DUPLICATE_EMAIL)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(
                                    name = "서버 오류",
                                    value = AuthSwaggerExamples.INTERNAL_SERVER_ERROR
                            )
                    )
            )
    })
    ResponseEntity<SignupResponseDto> signup(SignupRequestDto request);

    @Operation(summary = "로그인", description = "이메일과 비밀번호를 검증하고 액세스 토큰을 발급합니다.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "로그인 성공",
                    content = @Content(
                            schema = @Schema(implementation = LoginResponseDto.class),
                            examples = @ExampleObject(value = AuthSwaggerExamples.LOGIN_SUCCESS)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "잘못된 요청",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "잘못된 요청", value = AuthSwaggerExamples.BAD_REQUEST),
                                    @ExampleObject(name = "검증 실패", value = AuthSwaggerExamples.VALIDATION_FAILED)
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "인증 필요",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(name = "인증 필요", value = AuthSwaggerExamples.UNAUTHORIZED)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(
                                    name = "서버 오류",
                                    value = AuthSwaggerExamples.INTERNAL_SERVER_ERROR
                            )
                    )
            )
    })
    ResponseEntity<LoginResponseDto> login(LoginRequestDto request);
}
