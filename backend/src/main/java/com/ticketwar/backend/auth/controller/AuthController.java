package com.ticketwar.backend.auth.controller;

import com.ticketwar.backend.auth.dto.LoginRequestDto;
import com.ticketwar.backend.auth.dto.LoginResponseDto;
import com.ticketwar.backend.auth.dto.SignupRequestDto;
import com.ticketwar.backend.auth.dto.SignupResponseDto;
import com.ticketwar.backend.auth.service.AuthService;
import com.ticketwar.backend.global.docs.SwaggerCommonErrorResponses;
import com.ticketwar.backend.global.docs.SwaggerExampleValues;
import com.ticketwar.backend.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    @Operation(summary = "회원가입", description = "신규 사용자를 생성하고 기본 권한(USER)으로 등록합니다.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201",
                    description = "회원가입 성공",
                    content = @Content(
                            schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                            examples = @ExampleObject(value = SwaggerExampleValues.SIGNUP_SUCCESS)
                    )
            )
    })
    @SwaggerCommonErrorResponses
    public ResponseEntity<ApiResponse<SignupResponseDto>> signup(@Valid @RequestBody SignupRequestDto request) {
        SignupResponseDto response = authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @PostMapping("/login")
    @Operation(summary = "로그인", description = "이메일과 비밀번호를 검증하고 액세스 토큰을 발급합니다.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "로그인 성공",
                    content = @Content(
                            schema = @Schema(implementation = com.ticketwar.backend.global.response.ApiResponse.class),
                            examples = @ExampleObject(value = SwaggerExampleValues.LOGIN_SUCCESS)
                    )
            )
    })
    @SwaggerCommonErrorResponses
    public ResponseEntity<ApiResponse<LoginResponseDto>> login(@Valid @RequestBody LoginRequestDto request) {
        return ResponseEntity.ok(ApiResponse.success(authService.login(request)));
    }
}
