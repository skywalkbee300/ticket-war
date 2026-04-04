package com.ticketwar.backend.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ticketwar.backend.global.security.jwt.JwtProperties;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;

class RefreshTokenCookieManagerTest {

  private RefreshTokenCookieManager refreshTokenCookieManager;

  @BeforeEach
  void setUp() {
    JwtProperties jwtProperties = new JwtProperties();
    jwtProperties.setSecret("change-this-to-at-least-32-bytes-secret-key");
    jwtProperties.setAccessTokenExpirationSeconds(3600L);
    jwtProperties.setRefreshTokenExpirationSeconds(7200L);
    jwtProperties.setRefreshTokenCookieName("refresh_token");
    jwtProperties.setRefreshTokenCookieSecure(false);
    jwtProperties.setRefreshTokenCookieSameSite("Lax");

    refreshTokenCookieManager = new RefreshTokenCookieManager(jwtProperties);
  }

  @Test
  void addRefreshTokenCookie_should_append_set_cookie_header() {
    HttpHeaders headers = new HttpHeaders();

    refreshTokenCookieManager.addRefreshTokenCookie(headers, "refresh-token-value");

    String cookieHeader = headers.getFirst(HttpHeaders.SET_COOKIE);
    assertNotNull(cookieHeader);
    assertTrue(cookieHeader.contains("refresh_token=refresh-token-value"));
    assertTrue(cookieHeader.contains("Max-Age=7200"));
    assertTrue(cookieHeader.contains("Path=/"));
    assertTrue(cookieHeader.contains("HttpOnly"));
    assertTrue(cookieHeader.contains("SameSite=Lax"));
  }

  @Test
  void expireRefreshTokenCookie_should_set_max_age_zero() {
    HttpHeaders headers = new HttpHeaders();

    refreshTokenCookieManager.expireRefreshTokenCookie(headers);

    String cookieHeader = headers.getFirst(HttpHeaders.SET_COOKIE);
    assertNotNull(cookieHeader);
    assertTrue(cookieHeader.contains("refresh_token="));
    assertTrue(cookieHeader.contains("Max-Age=0"));
  }

  @Test
  void resolveRefreshToken_should_return_cookie_value_when_present() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setCookies(
        new Cookie("other", "x"), new Cookie("refresh_token", "refresh-token-value"));

    String resolved = refreshTokenCookieManager.resolveRefreshToken(request);

    assertEquals("refresh-token-value", resolved);
  }

  @Test
  void resolveRefreshToken_should_return_null_when_cookie_not_present() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setCookies(new Cookie("other", "x"));

    assertNull(refreshTokenCookieManager.resolveRefreshToken(request));
  }
}
