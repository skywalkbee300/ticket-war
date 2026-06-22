package com.ticketwar.backend.ticket.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.ticket.dto.TicketVerifyRequestDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.service.TicketService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@ExtendWith(MockitoExtension.class)
class TicketAdminControllerTest {

  @Mock private TicketService ticketService;

  private TicketAdminController controller;

  @BeforeEach
  void setUp() {
    controller = new TicketAdminController(ticketService, new AdminAuthorizationService());
  }

  @Test
  void verifyAndCheckIn_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_GATE_ADMIN")));
    TicketVerifyRequestDto request = new TicketVerifyRequestDto("signed-qr-token", "GATE-A");
    TicketVerifyResponseDto serviceResponse =
        new TicketVerifyResponseDto(
            "tk_1", true, "CHECKED_IN", 1L, 101L, "GATE-A", OffsetDateTime.now());
    when(ticketService.verifyAndCheckIn(adminId, request.qrToken(), request.gate()))
        .thenReturn(serviceResponse);

    ResponseEntity<TicketVerifyResponseDto> response =
        controller.verifyAndCheckIn(adminId, authentication, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("CHECKED_IN", response.getBody().status());
    verify(ticketService).verifyAndCheckIn(adminId, request.qrToken(), request.gate());
  }

  @Test
  void verifyAndCheckIn_shouldThrowForbidden_whenAdminAuthorityMissing() {
    Long userId = 2L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    TicketVerifyRequestDto request = new TicketVerifyRequestDto("signed-qr-token", "GATE-A");

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> controller.verifyAndCheckIn(userId, authentication, request));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verify(ticketService, never()).verifyAndCheckIn(userId, request.qrToken(), request.gate());
  }
}
