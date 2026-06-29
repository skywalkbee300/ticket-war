package com.ticketwar.backend.reservation.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.reservation.dto.AdminForceReleaseRequestDto;
import com.ticketwar.backend.reservation.dto.AdminForceReleaseResponseDto;
import com.ticketwar.backend.reservation.service.ReservationService;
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
class ReservationAdminControllerTest {

  @Mock private ReservationService reservationService;

  private ReservationAdminController controller;

  @BeforeEach
  void setUp() {
    controller =
        new ReservationAdminController(reservationService, new AdminAuthorizationService());
  }

  @Test
  void forceRelease_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Long reservationId = 1001L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));

    AdminForceReleaseResponseDto responseDto =
        new AdminForceReleaseResponseDto(
            adminId,
            reservationId,
            1L,
            101L,
            "FAILED",
            "AVAILABLE",
            "결제 실패 복구",
            OffsetDateTime.parse("2026-04-05T12:40:00+09:00"));
    when(reservationService.forceReleaseByAdmin(adminId, "OPS_ADMIN", reservationId, "결제 실패 복구"))
        .thenReturn(responseDto);

    ResponseEntity<AdminForceReleaseResponseDto> response =
        controller.forceRelease(
            adminId, authentication, reservationId, new AdminForceReleaseRequestDto("결제 실패 복구"));

    assertEquals(200, response.getStatusCode().value());
    assertEquals("AVAILABLE", response.getBody().seatStatus());
    verify(reservationService).forceReleaseByAdmin(adminId, "OPS_ADMIN", reservationId, "결제 실패 복구");
  }

  @Test
  void forceRelease_shouldThrowForbidden_whenAdminAuthorityMissing() {
    Long userId = 2L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                controller.forceRelease(
                    userId, authentication, 1001L, new AdminForceReleaseRequestDto("권한 없는 요청")));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verify(reservationService, never()).forceReleaseByAdmin(userId, 1001L, "권한 없는 요청");
  }
}
