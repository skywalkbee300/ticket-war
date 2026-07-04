package com.ticketwar.backend.global.security.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ticketwar.backend.global.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

  private static final long ACCESS_EXPIRATION_SECONDS = 3600L;
  private static final long REFRESH_EXPIRATION_SECONDS = 7200L;
  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  private JwtTokenProvider jwtTokenProvider;

  @BeforeEach
  void setUp() {
    JwtProperties jwtProperties = new JwtProperties();
    jwtProperties.setSecret("change-this-to-at-least-32-bytes-secret-key");
    jwtProperties.setAccessTokenExpirationSeconds(ACCESS_EXPIRATION_SECONDS);
    jwtProperties.setRefreshTokenExpirationSeconds(REFRESH_EXPIRATION_SECONDS);
    jwtProperties.setRefreshTokenCookieName("refresh_token");
    jwtProperties.setRefreshTokenCookieSecure(false);
    jwtProperties.setRefreshTokenCookieSameSite("Lax");

    jwtTokenProvider = new JwtTokenProvider(jwtProperties, FIXED_CLOCK);
    jwtTokenProvider.initialize();
  }

  @Test
  void generateAccessToken_should_include_user_role_and_token_type() {
    Long userId = 123L;

    String accessToken = jwtTokenProvider.generateAccessToken(userId, Role.USER);

    assertTrue(jwtTokenProvider.validateToken(accessToken));
    assertTrue(jwtTokenProvider.isAccessToken(accessToken));
    assertFalse(jwtTokenProvider.isRefreshToken(accessToken));
    assertEquals(userId, jwtTokenProvider.getUserId(accessToken));
    assertEquals(Role.USER, jwtTokenProvider.getRole(accessToken));
    assertNotNull(jwtTokenProvider.getJti(accessToken));
    assertEquals(
        ACCESS_EXPIRATION_SECONDS, jwtTokenProvider.getRemainingValiditySeconds(accessToken));
  }

  @Test
  void generateRefreshToken_should_include_refresh_token_type() {
    String refreshToken = jwtTokenProvider.generateRefreshToken(456L);

    assertTrue(jwtTokenProvider.validateToken(refreshToken));
    assertTrue(jwtTokenProvider.isRefreshToken(refreshToken));
    assertFalse(jwtTokenProvider.isAccessToken(refreshToken));
  }

  @Test
  void validateToken_should_return_false_for_invalid_token() {
    assertFalse(jwtTokenProvider.validateToken("invalid-token-value"));
  }
}
