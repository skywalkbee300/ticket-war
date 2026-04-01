package com.ticketwar.backend.auth.service;

import com.ticketwar.backend.auth.dto.LoginRequestDto;
import com.ticketwar.backend.auth.dto.LoginResponseDto;
import com.ticketwar.backend.auth.dto.RefreshTokenResponseDto;
import com.ticketwar.backend.auth.dto.SignupRequestDto;
import com.ticketwar.backend.auth.dto.SignupResponseDto;
import com.ticketwar.backend.auth.exception.AuthErrorCode;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.global.security.jwt.JwtProperties;
import com.ticketwar.backend.global.security.jwt.JwtTokenProvider;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final RefreshTokenStore refreshTokenStore;
    private final AccessTokenBlacklistStore accessTokenBlacklistStore;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            JwtProperties jwtProperties,
            RefreshTokenStore refreshTokenStore,
            AccessTokenBlacklistStore accessTokenBlacklistStore
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtProperties = jwtProperties;
        this.refreshTokenStore = refreshTokenStore;
        this.accessTokenBlacklistStore = accessTokenBlacklistStore;
    }

    public LoginResult login(LoginRequestDto request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BusinessException(AuthErrorCode.INVALID_CREDENTIALS);
        }

        return issueTokens(user);
    }

    public RefreshTokenResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        if (!jwtTokenProvider.validateToken(refreshToken) || !jwtTokenProvider.isRefreshToken(refreshToken)) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        String oldJti = jwtTokenProvider.getJti(refreshToken);
        if (oldJti == null || oldJti.isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        Long userId = jwtTokenProvider.getUserId(refreshToken);
        Long storedUserId = refreshTokenStore.findUserIdByJti(oldJti);

        if (storedUserId == null || !storedUserId.equals(userId)) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        refreshTokenStore.delete(oldJti);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        TokenPair tokenPair = createTokenPair(user);
        persistRefreshToken(tokenPair.refreshToken());

        return new RefreshTokenResult(
                new RefreshTokenResponseDto(
                        tokenPair.accessToken(),
                        "Bearer",
                        jwtProperties.getAccessTokenExpirationSeconds()
                ),
                tokenPair.refreshToken()
        );
    }

    public void logout(String refreshToken, String accessToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            // pass
        } else if (jwtTokenProvider.validateToken(refreshToken) && jwtTokenProvider.isRefreshToken(refreshToken)) {
            String jti = jwtTokenProvider.getJti(refreshToken);
            if (jti != null && !jti.isBlank()) {
                refreshTokenStore.delete(jti);
            }
        }

        if (accessToken == null || accessToken.isBlank()) {
            return;
        }

        if (!jwtTokenProvider.validateToken(accessToken) || !jwtTokenProvider.isAccessToken(accessToken)) {
            return;
        }

        String accessJti = jwtTokenProvider.getJti(accessToken);
        if (accessJti == null || accessJti.isBlank()) {
            return;
        }
        long ttl = jwtTokenProvider.getRemainingValiditySeconds(accessToken);
        accessTokenBlacklistStore.blacklist(accessJti, Duration.ofSeconds(ttl));
    }

    public SignupResponseDto signup(SignupRequestDto request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL);
        }

        User user = new User(
                request.email(),
                passwordEncoder.encode(request.password()),
                Role.USER
        );

        User savedUser = userRepository.save(user);
        return new SignupResponseDto(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getRole().name()
        );
    }

    private LoginResult issueTokens(User user) {
        TokenPair tokenPair = createTokenPair(user);
        persistRefreshToken(tokenPair.refreshToken());

        return new LoginResult(
                new LoginResponseDto(
                        tokenPair.accessToken(),
                        "Bearer",
                        jwtProperties.getAccessTokenExpirationSeconds()
                ),
                tokenPair.refreshToken()
        );
    }

    private TokenPair createTokenPair(User user) {
        String accessToken = jwtTokenProvider.generateAccessToken(user.getId(), user.getRole());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getId());
        return new TokenPair(accessToken, refreshToken);
    }

    private void persistRefreshToken(String refreshToken) {
        String jti = jwtTokenProvider.getJti(refreshToken);
        Long userId = jwtTokenProvider.getUserId(refreshToken);
        refreshTokenStore.save(
                jti,
                userId,
                Duration.ofSeconds(jwtProperties.getRefreshTokenExpirationSeconds())
        );
    }

    public record LoginResult(
            LoginResponseDto response,
            String refreshToken
    ) {
    }

    public record RefreshTokenResult(
            RefreshTokenResponseDto response,
            String refreshToken
    ) {
    }

    private record TokenPair(
            String accessToken,
            String refreshToken
    ) {
    }
}
