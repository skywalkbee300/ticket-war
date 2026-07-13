package com.ticketwar.backend.global.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class GatewayAuthenticationControllerTest {

  private final AdminAuthorizationService authorizationService =
      org.mockito.Mockito.mock(AdminAuthorizationService.class);
  private final GatewayAuthenticationController controller =
      new GatewayAuthenticationController(authorizationService);

  @Test
  void authenticate_shouldReturnVerifiedIdentityHeaders() {
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(
            7L, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));

    ResponseEntity<Void> response =
        controller.authenticate(7L, authentication, "OPS_ADMIN,PAYMENT_ADMIN");

    assertEquals(204, response.getStatusCode().value());
    assertEquals("7", response.getHeaders().getFirst("X-Authenticated-User-Id"));
    assertEquals("OPS_ADMIN", response.getHeaders().getFirst("X-Authenticated-User-Role"));
    verify(authorizationService).requireAny(authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN);
  }

  @Test
  void authenticate_shouldRejectUnknownRequiredRole() {
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(
            7L, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));

    assertThrows(
        IllegalArgumentException.class,
        () -> controller.authenticate(7L, authentication, "UNKNOWN_ADMIN"));
  }

  @Test
  void authenticate_shouldSupportUserRouteWithoutRoleConstraint() {
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(9L, null, List.of());

    ResponseEntity<Void> response = controller.authenticate(9L, authentication, null);

    assertEquals("9", response.getHeaders().getFirst("X-Authenticated-User-Id"));
    assertEquals("USER", response.getHeaders().getFirst("X-Authenticated-User-Role"));
  }

  @Test
  void authenticate_shouldForwardRoleThatMatchedRouteConstraint() {
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(
            7L,
            null,
            List.of(
                new SimpleGrantedAuthority("ROLE_USER"),
                new SimpleGrantedAuthority("ROLE_PAYMENT_ADMIN")));

    ResponseEntity<Void> response =
        controller.authenticate(7L, authentication, "OPS_ADMIN,PAYMENT_ADMIN");

    assertEquals("PAYMENT_ADMIN", response.getHeaders().getFirst("X-Authenticated-User-Role"));
  }
}
