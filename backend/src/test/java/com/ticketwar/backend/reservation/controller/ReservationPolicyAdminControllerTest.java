package com.ticketwar.backend.reservation.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.reservation.dto.AdminStadiumPolicyResponseDto;
import com.ticketwar.backend.reservation.dto.AdminUpsertStadiumPolicyRequestDto;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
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
class ReservationPolicyAdminControllerTest {

  @Mock private ReservationPolicyService reservationPolicyService;

  private ReservationPolicyAdminController controller;

  @BeforeEach
  void setUp() {
    controller =
        new ReservationPolicyAdminController(
            reservationPolicyService, new AdminAuthorizationService());
  }

  @Test
  void getPolicyByStadium_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_POLICY_ADMIN")));
    AdminStadiumPolicyResponseDto responseDto =
        new AdminStadiumPolicyResponseDto("잠실 야구장", 2, 10080, 10, 30, "DEFAULT", null, null);
    when(reservationPolicyService.getPolicyByStadium("잠실 야구장")).thenReturn(responseDto);

    ResponseEntity<AdminStadiumPolicyResponseDto> response =
        controller.getPolicyByStadium(adminId, authentication, "잠실 야구장");

    assertEquals(200, response.getStatusCode().value());
    assertEquals("잠실 야구장", response.getBody().stadiumName());
    verify(reservationPolicyService).getPolicyByStadium("잠실 야구장");
  }

  @Test
  void upsertPolicyByStadium_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_POLICY_ADMIN")));
    AdminUpsertStadiumPolicyRequestDto request =
        new AdminUpsertStadiumPolicyRequestDto("잠실 야구장", 3, 20160, 15, 60);
    AdminStadiumPolicyResponseDto responseDto =
        new AdminStadiumPolicyResponseDto(
            "잠실 야구장",
            3,
            20160,
            15,
            60,
            "STADIUM_OVERRIDE",
            adminId,
            OffsetDateTime.parse("2026-04-05T20:50:00+09:00"));
    when(reservationPolicyService.upsertPolicyByStadium(adminId, request)).thenReturn(responseDto);

    ResponseEntity<AdminStadiumPolicyResponseDto> response =
        controller.upsertPolicyByStadium(adminId, authentication, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("STADIUM_OVERRIDE", response.getBody().policySource());
    verify(reservationPolicyService).upsertPolicyByStadium(adminId, request);
  }

  @Test
  void upsertPolicyByStadium_shouldThrowForbidden_whenAdminAuthorityMissing() {
    Long userId = 2L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    AdminUpsertStadiumPolicyRequestDto request =
        new AdminUpsertStadiumPolicyRequestDto("잠실 야구장", 3, 20160, 15, 60);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> controller.upsertPolicyByStadium(userId, authentication, request));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verify(reservationPolicyService, never()).upsertPolicyByStadium(userId, request);
  }
}
