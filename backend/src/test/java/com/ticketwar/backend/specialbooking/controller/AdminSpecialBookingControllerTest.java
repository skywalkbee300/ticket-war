package com.ticketwar.backend.specialbooking.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCreateRequestDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingResponseDto;
import com.ticketwar.backend.specialbooking.service.SpecialBookingService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@ExtendWith(MockitoExtension.class)
class AdminSpecialBookingControllerTest {

  @Mock private SpecialBookingService specialBookingService;

  private AdminSpecialBookingController controller;

  @BeforeEach
  void setUp() {
    controller =
        new AdminSpecialBookingController(specialBookingService, new AdminAuthorizationService());
  }

  @Test
  void createSpecialBooking_shouldAllowBoxOfficeAdminForBoxOfficeChannel() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_BOX_OFFICE_ADMIN")));
    AdminSpecialBookingCreateRequestDto request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.BOX_OFFICE, 30000, "현장 판매");
    AdminSpecialBookingResponseDto responseDto =
        new AdminSpecialBookingResponseDto(
            100L,
            "CONFIRMED",
            200L,
            "pay_special",
            "SUCCESS",
            "tk_special",
            "ISSUED",
            1L,
            10L,
            20L,
            "BOX_OFFICE",
            "GENERAL",
            30000,
            30000,
            "BOOKED",
            null,
            null,
            null);
    when(specialBookingService.createSpecialBooking(adminId, "BOX_OFFICE_ADMIN", request))
        .thenReturn(responseDto);

    var response = controller.createSpecialBooking(adminId, authentication, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("BOX_OFFICE", response.getBody().channel());
    verify(specialBookingService).createSpecialBooking(adminId, "BOX_OFFICE_ADMIN", request);
  }

  @Test
  void createSpecialBooking_shouldDenyUserForInvitationChannel() {
    Long userId = 2L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    AdminSpecialBookingCreateRequestDto request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.INVITATION, null, "초대권");

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> controller.createSpecialBooking(userId, authentication, request));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verify(specialBookingService, never()).createSpecialBooking(userId, "USER", request);
  }
}
