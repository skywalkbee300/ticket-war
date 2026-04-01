package com.ticketwar.backend.auth.controller;

import com.ticketwar.backend.auth.dto.LoginRequestDto;
import com.ticketwar.backend.auth.dto.LoginResponseDto;
import com.ticketwar.backend.auth.dto.RefreshTokenResponseDto;
import com.ticketwar.backend.auth.dto.SignupRequestDto;
import com.ticketwar.backend.auth.dto.SignupResponseDto;
import com.ticketwar.backend.auth.docs.AuthApiDocs;
import com.ticketwar.backend.auth.service.AuthService;
import com.ticketwar.backend.auth.service.RefreshTokenCookieManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController implements AuthApiDocs {
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final RefreshTokenCookieManager refreshTokenCookieManager;

    public AuthController(AuthService authService, RefreshTokenCookieManager refreshTokenCookieManager) {
        this.authService = authService;
        this.refreshTokenCookieManager = refreshTokenCookieManager;
    }

    @PostMapping("/signup")
    @Override
    public ResponseEntity<SignupResponseDto> signup(@Valid @RequestBody SignupRequestDto request) {
        SignupResponseDto response = authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    @Override
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto request) {
        AuthService.LoginResult result = authService.login(request);
        HttpHeaders headers = new HttpHeaders();
        refreshTokenCookieManager.addRefreshTokenCookie(headers, result.refreshToken());
        return ResponseEntity.ok()
                .headers(headers)
                .body(result.response());
    }

    @PostMapping("/refresh")
    @Override
    public ResponseEntity<RefreshTokenResponseDto> refresh(HttpServletRequest request) {
        String refreshToken = refreshTokenCookieManager.resolveRefreshToken(request);
        AuthService.RefreshTokenResult result = authService.refresh(refreshToken);
        HttpHeaders headers = new HttpHeaders();
        refreshTokenCookieManager.addRefreshTokenCookie(headers, result.refreshToken());
        return ResponseEntity.ok()
                .headers(headers)
                .body(result.response());
    }

    @PostMapping("/logout")
    @Override
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String refreshToken = refreshTokenCookieManager.resolveRefreshToken(request);
        String accessToken = resolveAccessToken(request);
        authService.logout(refreshToken, accessToken);
        HttpHeaders headers = new HttpHeaders();
        refreshTokenCookieManager.expireRefreshTokenCookie(headers);
        return ResponseEntity.noContent()
                .headers(headers)
                .build();
    }

    private String resolveAccessToken(HttpServletRequest request) {
        String authorizationHeader = request.getHeader(AUTHORIZATION_HEADER);
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return authorizationHeader.substring(BEARER_PREFIX.length());
    }
}
