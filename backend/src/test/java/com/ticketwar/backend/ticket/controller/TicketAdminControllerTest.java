package com.ticketwar.backend.ticket.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.ticket.dto.AdminTicketCheckInStatsResponseDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyRequestDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import com.ticketwar.backend.ticket.service.TicketCheckInEventService;
import com.ticketwar.backend.ticket.service.TicketCheckInRuntimePort;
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

  @Mock private TicketCheckInRuntimePort ticketCheckInRuntimePort;
  @Mock private TicketCheckInEventService ticketCheckInEventService;

  private TicketAdminController controller;

  @BeforeEach
  void setUp() {
    controller =
        new TicketAdminController(
            ticketCheckInRuntimePort, ticketCheckInEventService, new AdminAuthorizationService());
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
    when(ticketCheckInRuntimePort.verifyAndCheckIn(adminId, request.qrToken(), request.gate()))
        .thenReturn(serviceResponse);

    ResponseEntity<TicketVerifyResponseDto> response =
        controller.verifyAndCheckIn(adminId, authentication, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("CHECKED_IN", response.getBody().status());
    verify(ticketCheckInRuntimePort).verifyAndCheckIn(adminId, request.qrToken(), request.gate());
    verify(ticketCheckInEventService).recordSuccess(adminId, serviceResponse);
  }

  @Test
  void verifyAndCheckIn_shouldRecordFailure_whenServiceThrows() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_GATE_ADMIN")));
    TicketVerifyRequestDto request = new TicketVerifyRequestDto("signed-qr-token", "GATE-B");
    BusinessException exception = new BusinessException(TicketErrorCode.TICKET_ALREADY_CHECKED_IN);
    when(ticketCheckInRuntimePort.verifyAndCheckIn(adminId, request.qrToken(), request.gate()))
        .thenThrow(exception);

    BusinessException thrown =
        assertThrows(
            BusinessException.class,
            () -> controller.verifyAndCheckIn(adminId, authentication, request));

    assertEquals(TicketErrorCode.TICKET_ALREADY_CHECKED_IN, thrown.getErrorCode());
    verify(ticketCheckInEventService).recordFailure(adminId, "GATE-B", exception);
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
    verify(ticketCheckInRuntimePort, never())
        .verifyAndCheckIn(userId, request.qrToken(), request.gate());
    verify(ticketCheckInEventService, never()).recordFailure(any(), any(), any());
  }

  @Test
  void getCheckInStats_shouldReturnStats_whenAuditorAuthorityPresent() {
    Long adminId = 3L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_AUDITOR")));
    OffsetDateTime from = OffsetDateTime.now().minusHours(1);
    OffsetDateTime to = OffsetDateTime.now();
    AdminTicketCheckInStatsResponseDto stats =
        new AdminTicketCheckInStatsResponseDto(
            from, to, 1, 1, 0, 0, List.of(), List.of(), List.of());
    when(ticketCheckInEventService.getStats(from, to)).thenReturn(stats);

    ResponseEntity<AdminTicketCheckInStatsResponseDto> response =
        controller.getCheckInStats(authentication, from, to);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(1, response.getBody().totalCount());
    verify(ticketCheckInEventService).getStats(from, to);
  }
}
