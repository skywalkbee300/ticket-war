package com.ticketwar.backend.global.security.jwt;

import static com.ticketwar.backend.support.DomainFixtures.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.auth.service.AccessTokenBlacklistStore;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

  @Mock private JwtTokenProvider jwtTokenProvider;
  @Mock private AccessTokenBlacklistStore accessTokenBlacklistStore;
  @Mock private UserRepository userRepository;

  private JwtAuthenticationFilter filter;

  @BeforeEach
  void setUp() {
    filter =
        new JwtAuthenticationFilter(jwtTokenProvider, accessTokenBlacklistStore, userRepository);
    SecurityContextHolder.clearContext();
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void doFilter_shouldAuthenticateWithCurrentDatabaseRole() throws Exception {
    User currentUser = user(1L, "policy@example.com", "encoded", Role.POLICY_ADMIN);
    stubValidAccessToken("access-token", 1L, "access-jti");
    when(userRepository.findById(1L)).thenReturn(Optional.of(currentUser));

    filter.doFilter(
        requestWithBearer("access-token"), new MockHttpServletResponse(), new MockFilterChain());

    var authentication = SecurityContextHolder.getContext().getAuthentication();
    assertEquals(1L, authentication.getPrincipal());
    assertTrue(
        authentication.getAuthorities().stream()
            .anyMatch(authority -> authority.getAuthority().equals("ROLE_POLICY_ADMIN")));
    verify(jwtTokenProvider, never()).getRole("access-token");
  }

  @Test
  void doFilter_shouldSkipAuthenticationWhenUserIsInactive() throws Exception {
    User inactiveUser = user(1L, "fan@example.com", "encoded", Role.USER);
    inactiveUser.deactivate("user requested", OffsetDateTime.now());
    stubValidAccessToken("access-token", 1L, "access-jti");
    when(userRepository.findById(1L)).thenReturn(Optional.of(inactiveUser));

    filter.doFilter(
        requestWithBearer("access-token"), new MockHttpServletResponse(), new MockFilterChain());

    assertNull(SecurityContextHolder.getContext().getAuthentication());
  }

  @Test
  void doFilter_shouldSkipUserLookupWhenAccessTokenIsBlacklisted() throws Exception {
    when(jwtTokenProvider.validateToken("access-token")).thenReturn(true);
    when(jwtTokenProvider.isAccessToken("access-token")).thenReturn(true);
    when(jwtTokenProvider.getJti("access-token")).thenReturn("access-jti");
    when(accessTokenBlacklistStore.isBlacklisted("access-jti")).thenReturn(true);

    filter.doFilter(
        requestWithBearer("access-token"), new MockHttpServletResponse(), new MockFilterChain());

    assertNull(SecurityContextHolder.getContext().getAuthentication());
    verify(userRepository, never()).findById(1L);
  }

  private void stubValidAccessToken(String token, Long userId, String jti) {
    when(jwtTokenProvider.validateToken(token)).thenReturn(true);
    when(jwtTokenProvider.isAccessToken(token)).thenReturn(true);
    when(jwtTokenProvider.getJti(token)).thenReturn(jti);
    when(accessTokenBlacklistStore.isBlacklisted(jti)).thenReturn(false);
    when(jwtTokenProvider.getUserId(token)).thenReturn(userId);
  }

  private MockHttpServletRequest requestWithBearer(String token) {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/account/me");
    request.addHeader("Authorization", "Bearer " + token);
    return request;
  }
}
