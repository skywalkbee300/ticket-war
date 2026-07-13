package com.ticketwar.backend.groupbooking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingAssignRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingBlockRequestDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingCreateRequestDto;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequest;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequestStatus;
import com.ticketwar.backend.groupbooking.exception.GroupBookingErrorCode;
import com.ticketwar.backend.groupbooking.repository.GroupBookingRequestRepository;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCreateRequestDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingResponseDto;
import com.ticketwar.backend.specialbooking.service.SpecialBookingService;
import com.ticketwar.backend.support.DomainFixtures;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class GroupBookingServiceTest {

  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.now(), ZoneId.systemDefault());

  @Mock private GroupBookingRequestRepository groupBookingRequestRepository;
  @Mock private GameRepository gameRepository;
  @Mock private SeatRepository seatRepository;
  @Mock private UserRepository userRepository;
  @Mock private ReservationRepository reservationRepository;
  @Mock private PaymentRepository paymentRepository;
  @Mock private SpecialBookingService specialBookingService;
  @Mock private PaymentTicketPort paymentTicketPort;
  @Mock private AdminAuditLogService adminAuditLogService;

  private GroupBookingService service;

  @BeforeEach
  void setUp() {
    service =
        new GroupBookingService(
            groupBookingRequestRepository,
            gameRepository,
            seatRepository,
            userRepository,
            reservationRepository,
            paymentRepository,
            specialBookingService,
            paymentTicketPort,
            adminAuditLogService,
            FIXED_CLOCK);
  }

  @Test
  void createRequest_shouldPersistRequestedGroupBooking() {
    Game game = DomainFixtures.game(1L);
    when(userRepository.existsById(20L)).thenReturn(true);
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
    when(groupBookingRequestRepository.save(any(GroupBookingRequest.class)))
        .thenAnswer(
            invocation -> {
              GroupBookingRequest request = invocation.getArgument(0);
              ReflectionTestUtils.setField(request, "id", 10L);
              return request;
            });

    var response =
        service.createRequest(
            20L,
            new GroupBookingCreateRequestDto(
                1L, 12, "1루", null, 50000, "홍길동", "010-0000-0000", "회사 단체 관람"));

    assertEquals(10L, response.requestId());
    assertEquals("REQUESTED", response.status());
    assertEquals(12, response.requestedSeatCount());
    assertEquals("1루", response.preferredSection());
  }

  @Test
  void createRequest_shouldRejectUnavailableGame() {
    Game game = DomainFixtures.game(1L);
    game.cancel("경기 취소");
    when(userRepository.existsById(20L)).thenReturn(true);
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.createRequest(
                    20L,
                    new GroupBookingCreateRequestDto(
                        1L, 12, "1루", null, 50000, "홍길동", "010-0000-0000", null)));

    assertEquals(GroupBookingErrorCode.GROUP_BOOKING_GAME_NOT_AVAILABLE, exception.getErrorCode());
    verify(groupBookingRequestRepository, never()).save(any());
  }

  @Test
  void assignAdminRequest_shouldIssueGroupBookingsAndConfirmRequest() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, "3루", null, 70000, "담당자", "010-1111-2222", "단체");
    ReflectionTestUtils.setField(request, "id", 100L);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));
    when(specialBookingService.createSpecialBooking(any(), any(), any()))
        .thenReturn(response(1001L, 101L), response(1002L, 102L));

    var response =
        service.assignAdminRequest(
            1L,
            "PAYMENT_ADMIN",
            100L,
            new AdminGroupBookingAssignRequestDto(List.of(101L, 102L), 65000, "단체 좌석 배정"));

    assertEquals("CONFIRMED", response.status());
    assertEquals(List.of(1001L, 1002L), response.assignedReservationIds());

    ArgumentCaptor<AdminSpecialBookingCreateRequestDto> captor =
        ArgumentCaptor.forClass(AdminSpecialBookingCreateRequestDto.class);
    verify(specialBookingService, times(2)).createSpecialBooking(any(), any(), captor.capture());
    assertEquals(BookingChannel.GROUP_BOOKING, captor.getAllValues().getFirst().channel());
    assertEquals(65000, captor.getAllValues().getFirst().price());
    verify(adminAuditLogService)
        .record(
            1L,
            "PAYMENT_ADMIN",
            "GROUP_BOOKING_ASSIGNED",
            "GROUP_BOOKING_REQUEST",
            "100",
            "단체 좌석 배정",
            "GROUP_BOOKING",
            "GAME",
            "1");
  }

  @Test
  void assignAdminRequest_shouldRejectSeatCountMismatch() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 3, null, null, null, "담당자", "010-1111-2222", null);
    ReflectionTestUtils.setField(request, "id", 100L);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.assignAdminRequest(
                    1L,
                    "PAYMENT_ADMIN",
                    100L,
                    new AdminGroupBookingAssignRequestDto(List.of(101L, 102L), null, "배정")));

    assertEquals(GroupBookingErrorCode.GROUP_BOOKING_SEAT_COUNT_MISMATCH, exception.getErrorCode());
  }

  @Test
  void assignAdminRequest_shouldRejectPastGameBeforeIssuing() {
    Game game = DomainFixtures.game(1L);
    ReflectionTestUtils.setField(game, "startsAt", OffsetDateTime.now().minusMinutes(1));
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, "3루", null, 70000, "담당자", "010-1111-2222", "단체");
    ReflectionTestUtils.setField(request, "id", 100L);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.assignAdminRequest(
                    1L,
                    "PAYMENT_ADMIN",
                    100L,
                    new AdminGroupBookingAssignRequestDto(List.of(101L, 102L), 65000, "단체 좌석 배정")));

    assertEquals(GroupBookingErrorCode.GROUP_BOOKING_GAME_NOT_AVAILABLE, exception.getErrorCode());
    verify(specialBookingService, never()).createSpecialBooking(any(), any(), any());
  }

  @Test
  void assignAdminRequest_shouldRejectDuplicateSeatIds() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, "3루", null, 70000, "담당자", "010-1111-2222", "단체");
    ReflectionTestUtils.setField(request, "id", 100L);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.assignAdminRequest(
                    1L,
                    "PAYMENT_ADMIN",
                    100L,
                    new AdminGroupBookingAssignRequestDto(List.of(101L, 101L), 65000, "배정")));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
    verify(specialBookingService, never()).createSpecialBooking(any(), any(), any());
  }

  @Test
  void blockAdminRequest_shouldHoldSeatsAndMarkRequestAssigned() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, "A", null, 100000, "담당자", "010-1111-2222", "단체");
    ReflectionTestUtils.setField(request, "id", 100L);
    Seat seat1 = DomainFixtures.seat(101L, game, SeatStatus.AVAILABLE);
    Seat seat2 = DomainFixtures.seat(102L, game, SeatStatus.AVAILABLE);
    ReflectionTestUtils.setField(seat2, "seatNumber", 2);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));
    when(seatRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(seat1));
    when(seatRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(seat2));
    when(reservationRepository.existsBySeatIdAndStatuses(any(), any())).thenReturn(false);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation reservation = invocation.getArgument(0);
              ReflectionTestUtils.setField(reservation, "id", reservation.getSeat().getId() + 1000);
              return reservation;
            });

    var response =
        service.blockAdminRequest(
            1L,
            "PAYMENT_ADMIN",
            100L,
            new AdminGroupBookingBlockRequestDto(
                List.of(101L, 102L), 65000, 120, "단체 결제 요청 전 좌석 블록"));

    assertEquals("ASSIGNED", response.status());
    assertEquals(List.of(1101L, 1102L), response.assignedReservationIds());
    assertNotNull(response.expiresAt());
    assertEquals(SeatStatus.HELD, seat1.getStatus());
    assertEquals(SeatStatus.HELD, seat2.getStatus());
    verify(adminAuditLogService)
        .record(
            1L,
            "PAYMENT_ADMIN",
            "GROUP_BOOKING_BLOCKED",
            "GROUP_BOOKING_REQUEST",
            "100",
            "단체 결제 요청 전 좌석 블록",
            "GROUP_BOOKING",
            "GAME",
            "1");
  }

  @Test
  void getMyRequests_shouldReturnUserRequests() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, "1루", null, 60000, "담당자", "010-1111-2222", "메모");
    ReflectionTestUtils.setField(request, "id", 100L);
    when(userRepository.existsById(20L)).thenReturn(true);
    when(groupBookingRequestRepository.findByUserIdOrderByIdDesc(20L)).thenReturn(List.of(request));

    var response = service.getMyRequests(20L);

    assertEquals(1, response.requests().size());
    assertEquals(100L, response.requests().getFirst().requestId());
    assertEquals("REQUESTED", response.requests().getFirst().status());
  }

  @Test
  void getMyRequest_shouldHideOtherUserRequest() {
    when(userRepository.existsById(20L)).thenReturn(true);
    when(groupBookingRequestRepository.findByIdAndUserId(100L, 20L)).thenReturn(Optional.empty());

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getMyRequest(20L, 100L));

    assertEquals(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND, exception.getErrorCode());
  }

  @Test
  void cancelMyRequest_shouldCancelOwnRequestedRequest() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, null, null, null, "담당자", "010-1111-2222", null);
    ReflectionTestUtils.setField(request, "id", 100L);
    when(userRepository.existsById(20L)).thenReturn(true);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

    var response = service.cancelMyRequest(20L, 100L, " 신청 취소 ");

    assertEquals("CANCELED", response.status());
    assertEquals("신청 취소", response.cancelReason());
    assertNotNull(response.canceledAt());
  }

  @Test
  void cancelMyRequest_shouldHideOtherUserRequest() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(21L, game, 2, null, null, null, "담당자", "010-1111-2222", null);
    ReflectionTestUtils.setField(request, "id", 100L);
    when(userRepository.existsById(20L)).thenReturn(true);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.cancelMyRequest(20L, 100L, "취소"));

    assertEquals(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND, exception.getErrorCode());
  }

  @Test
  void rejectAdminRequest_shouldRejectRequestedRequestAndRecordAudit() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, null, null, null, "담당자", "010-1111-2222", null);
    ReflectionTestUtils.setField(request, "id", 100L);
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

    var response = service.rejectAdminRequest(1L, "PAYMENT_ADMIN", 100L, " 좌석 부족 ");

    assertEquals("REJECTED", response.status());
    assertEquals("좌석 부족", response.rejectionReason());
    assertNotNull(response.rejectedAt());
    verify(adminAuditLogService)
        .record(
            1L,
            "PAYMENT_ADMIN",
            "GROUP_BOOKING_REJECTED",
            "GROUP_BOOKING_REQUEST",
            "100",
            "좌석 부족",
            "GROUP_BOOKING",
            "GAME",
            "1");
  }

  @Test
  void rejectAdminRequest_shouldRejectOnlyRequestedRequest() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, null, null, null, "담당자", "010-1111-2222", null);
    ReflectionTestUtils.setField(request, "id", 100L);
    request.confirmAssignment(1L, List.of(1001L, 1002L), java.time.OffsetDateTime.now());
    when(groupBookingRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.rejectAdminRequest(1L, "PAYMENT_ADMIN", 100L, "좌석 부족"));

    assertEquals(GroupBookingErrorCode.GROUP_BOOKING_INVALID_STATE, exception.getErrorCode());
  }

  @Test
  void getAdminRequests_shouldSearchByStatus() {
    Game game = DomainFixtures.game(1L);
    GroupBookingRequest request =
        GroupBookingRequest.create(20L, game, 2, null, null, null, "담당자", "010-1111-2222", null);
    ReflectionTestUtils.setField(request, "id", 100L);
    when(groupBookingRequestRepository.searchAdmin(1L, GroupBookingRequestStatus.REQUESTED, 20L))
        .thenReturn(List.of(request));

    var response = service.getAdminRequests(1L, GroupBookingRequestStatus.REQUESTED, 20L);

    assertEquals(1, response.requests().size());
    assertEquals(100L, response.requests().getFirst().requestId());
  }

  private AdminSpecialBookingResponseDto response(Long reservationId, Long seatId) {
    return new AdminSpecialBookingResponseDto(
        reservationId,
        "CONFIRMED",
        reservationId + 1000,
        "pay_" + reservationId,
        "SUCCESS",
        "tk_" + reservationId,
        "ISSUED",
        1L,
        seatId,
        20L,
        "GROUP_BOOKING",
        "GROUP_BOOKING_MANAGER",
        65000,
        65000,
        "BOOKED",
        null,
        java.time.OffsetDateTime.now(),
        null);
  }
}
