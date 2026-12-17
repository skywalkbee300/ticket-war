package com.ticketwar.backend.specialbooking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.integration.payment.PaymentTicketResult;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCreateRequestDto;
import com.ticketwar.backend.specialbooking.exception.SpecialBookingErrorCode;
import com.ticketwar.backend.support.DomainFixtures;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketStatus;
import com.ticketwar.backend.ticket.service.TicketHistoryProjection;
import com.ticketwar.backend.ticket.service.TicketHistoryProjectionPort;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SpecialBookingServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  @Mock private SeatRepository seatRepository;
  @Mock private UserRepository userRepository;
  @Mock private ReservationRepository reservationRepository;
  @Mock private PaymentRepository paymentRepository;
  @Mock private TicketHistoryProjectionPort ticketHistoryProjectionPort;
  @Mock private PaymentTicketPort paymentTicketPort;
  @Mock private AdminAuditLogService adminAuditLogService;

  @Mock
  private com.ticketwar.backend.membership.service.MembershipEligibilityService
      membershipEligibilityService;

  private SpecialBookingService service;

  @BeforeEach
  void setUp() {
    service =
        new SpecialBookingService(
            seatRepository,
            userRepository,
            reservationRepository,
            paymentRepository,
            ticketHistoryProjectionPort,
            paymentTicketPort,
            adminAuditLogService,
            FIXED_CLOCK,
            membershipEligibilityService,
            org.mockito.Mockito.mock(
                com.ticketwar.backend.game.service.SeasonSeatProtectionPort.class));
  }

  @Test
  void createSpecialBooking_shouldIssueInvitationTicketWithoutPaidAmount() {
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.AVAILABLE);
    AdminSpecialBookingCreateRequestDto request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.INVITATION, null, "구단 초대권 발급");
    when(userRepository.existsById(20L)).thenReturn(true);
    when(seatRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(seat));
    when(reservationRepository.existsBySeatIdAndStatuses(any(), anyList())).thenReturn(false);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation reservation = invocation.getArgument(0);
              ReflectionTestUtils.setField(reservation, "id", 100L);
              return reservation;
            });
    when(paymentRepository.save(any(Payment.class)))
        .thenAnswer(
            invocation -> {
              Payment payment = invocation.getArgument(0);
              ReflectionTestUtils.setField(payment, "id", 200L);
              return payment;
            });
    when(paymentTicketPort.issueForPaymentSuccess(any(Payment.class)))
        .thenReturn(new PaymentTicketResult(300L, "tk_special", 100L, "ISSUED"));

    var response = service.createSpecialBooking(1L, "SEAT_ADMIN", request);

    assertEquals("CONFIRMED", response.reservationStatus());
    assertEquals("SUCCESS", response.paymentStatus());
    assertEquals("tk_special", response.ticketNumber());
    assertEquals("BOOKED", response.seatStatus());
    assertEquals("INVITATION", response.channel());
    assertEquals(0, response.amount());
    verify(adminAuditLogService)
        .record(
            1L,
            "SEAT_ADMIN",
            "SPECIAL_BOOKING_ISSUED",
            "SPECIAL_BOOKING",
            "100",
            "구단 초대권 발급",
            "INVITATION",
            "GAME",
            "1");
  }

  @Test
  void createSpecialBooking_shouldCreateAdminHoldWithoutPaymentAndTicket() {
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.AVAILABLE);
    AdminSpecialBookingCreateRequestDto request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.ADMIN_HOLD, null, "운영 보류");
    when(userRepository.existsById(20L)).thenReturn(true);
    when(seatRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(seat));
    when(reservationRepository.existsBySeatIdAndStatuses(any(), anyList())).thenReturn(false);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation reservation = invocation.getArgument(0);
              ReflectionTestUtils.setField(reservation, "id", 101L);
              return reservation;
            });

    var response = service.createSpecialBooking(1L, "SEAT_ADMIN", request);

    assertEquals("HOLDING", response.reservationStatus());
    assertEquals("ADMIN_HELD", response.seatStatus());
    assertEquals("ADMIN_HOLD", response.channel());
    assertEquals("RESERVED_SEAT_HOLDER", response.audienceType());
    assertEquals(null, response.paymentRequestId());
    assertEquals(null, response.ticketNumber());
    verifyNoInteractions(paymentRepository, paymentTicketPort);
  }

  @Test
  void createSpecialBooking_shouldKeepSeasonTicketPaymentAmountZeroEvenWhenPriceProvided() {
    when(membershipEligibilityService.resolveAudienceType(any(), any(), any()))
        .thenReturn(BookingAudienceType.SEASON_TICKET_HOLDER);
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.AVAILABLE);
    AdminSpecialBookingCreateRequestDto request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.SEASON_TICKET, 120000, "시즌권 좌석 배정");
    when(userRepository.existsById(20L)).thenReturn(true);
    when(seatRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(seat));
    when(reservationRepository.existsBySeatIdAndStatuses(any(), anyList())).thenReturn(false);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation reservation = invocation.getArgument(0);
              ReflectionTestUtils.setField(reservation, "id", 102L);
              return reservation;
            });
    when(paymentRepository.save(any(Payment.class)))
        .thenAnswer(
            invocation -> {
              Payment payment = invocation.getArgument(0);
              ReflectionTestUtils.setField(payment, "id", 202L);
              return payment;
            });
    when(paymentTicketPort.issueForPaymentSuccess(any(Payment.class)))
        .thenReturn(new PaymentTicketResult(302L, "tk_season", 102L, "ISSUED"));

    var response = service.createSpecialBooking(1L, "POLICY_ADMIN", request);

    assertEquals(120000, response.priceSnapshot());
    assertEquals(0, response.amount());
    assertEquals("SEASON_TICKET_HOLDER", response.audienceType());
  }

  @Test
  void seasonTicketAssignmentRequiresMatchingClubMembership() {
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.AVAILABLE);
    when(userRepository.existsById(20L)).thenReturn(true);
    when(seatRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(seat));
    when(membershipEligibilityService.resolveAudienceType(any(), any(), any()))
        .thenReturn(BookingAudienceType.GENERAL);
    var request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.SEASON_TICKET, null, "시즌권 배정");
    assertThrows(
        BusinessException.class, () -> service.createSpecialBooking(1L, "POLICY_ADMIN", request));
    verify(reservationRepository, never()).save(any());
    verifyNoInteractions(paymentRepository, paymentTicketPort);
  }

  @Test
  void createSpecialBooking_shouldRejectAlreadyAssignedSeat() {
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.BOOKED);
    AdminSpecialBookingCreateRequestDto request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.SEASON_TICKET, null, "시즌권 좌석 배정");
    when(userRepository.existsById(20L)).thenReturn(true);
    when(seatRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(seat));

    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> service.createSpecialBooking(1L, "SEAT_ADMIN", request));

    assertEquals(
        SpecialBookingErrorCode.SPECIAL_BOOKING_SEAT_ALREADY_ASSIGNED, exception.getErrorCode());
    verify(reservationRepository, never()).save(any());
  }

  @Test
  void createSpecialBooking_shouldRejectUnavailableGame() {
    Game game = DomainFixtures.game(1L);
    game.cancel("경기 취소");
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.AVAILABLE);
    AdminSpecialBookingCreateRequestDto request =
        new AdminSpecialBookingCreateRequestDto(
            1L, 10L, 20L, BookingChannel.BOX_OFFICE, null, "현장 발권");
    when(userRepository.existsById(20L)).thenReturn(true);
    when(seatRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(seat));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.createSpecialBooking(1L, "BOX_OFFICE_ADMIN", request));

    assertEquals(
        SpecialBookingErrorCode.SPECIAL_BOOKING_GAME_NOT_AVAILABLE, exception.getErrorCode());
    verify(reservationRepository, never()).save(any());
    verifyNoInteractions(paymentRepository, paymentTicketPort);
  }

  @Test
  void cancelSpecialBooking_shouldCancelTicketPaymentReservationAndReleaseSeat() {
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.BOOKED);
    Reservation reservation =
        new Reservation(
            20L,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            null,
            BookingChannel.GROUP_BOOKING,
            BookingAudienceType.GROUP_BOOKING_MANAGER,
            50000);
    ReflectionTestUtils.setField(reservation, "id", 100L);
    reservation.confirm();
    Payment payment =
        DomainFixtures.payment(
            200L,
            reservation,
            "pay_special_group",
            "idem_special_group",
            50000,
            PaymentStatus.SUCCESS);
    Ticket ticket =
        DomainFixtures.ticket(300L, reservation, payment, "tk_group", "nonce", TicketStatus.ISSUED);
    when(reservationRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(reservation));
    when(paymentRepository.findHistoryByReservationIds(List.of(100L))).thenReturn(List.of(payment));
    TicketHistoryProjection issuedTicket = projection(ticket);
    ticket.markCancelled();
    TicketHistoryProjection cancelledTicket = projection(ticket);
    when(ticketHistoryProjectionPort.findByReservationIds(List.of(100L)))
        .thenReturn(List.of(issuedTicket), List.of(cancelledTicket));

    var response = service.cancelSpecialBooking(1L, "PAYMENT_ADMIN", 100L, "단체 관람 취소");

    assertEquals("CANCELLED", response.reservationStatus());
    assertEquals("CANCELLED", response.paymentStatus());
    assertEquals("CANCELLED", response.ticketStatus());
    assertEquals("AVAILABLE", response.seatStatus());
    verify(adminAuditLogService)
        .record(
            1L,
            "PAYMENT_ADMIN",
            "SPECIAL_BOOKING_CANCELLED",
            "SPECIAL_BOOKING",
            "100",
            "단체 관람 취소",
            "GROUP_BOOKING",
            "GAME",
            "1");
  }

  @Test
  void cancelSpecialBooking_shouldDenyActorRoleThatCannotManageChannel() {
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.BOOKED);
    Reservation reservation =
        new Reservation(
            20L,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            null,
            BookingChannel.SEASON_TICKET,
            BookingAudienceType.SEASON_TICKET_HOLDER,
            120000);
    ReflectionTestUtils.setField(reservation, "id", 103L);
    reservation.confirm();
    when(reservationRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(reservation));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.cancelSpecialBooking(1L, "BOX_OFFICE_ADMIN", 103L, "권한 불일치"));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verifyNoInteractions(paymentRepository, ticketHistoryProjectionPort, paymentTicketPort);
  }

  @Test
  void getSpecialBooking_shouldHideNonSpecialReservationAsNotFound() {
    Game game = DomainFixtures.game(1L);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.BOOKED);
    Reservation reservation =
        DomainFixtures.reservation(104L, 20L, game, seat, ReservationStatus.CONFIRMED, null);
    when(reservationRepository.findById(104L)).thenReturn(Optional.of(reservation));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getSpecialBooking(104L));

    assertEquals(SpecialBookingErrorCode.SPECIAL_BOOKING_NOT_FOUND, exception.getErrorCode());
    verifyNoInteractions(paymentRepository, ticketHistoryProjectionPort);
  }

  private TicketHistoryProjection projection(Ticket ticket) {
    return new TicketHistoryProjection(
        ticket.getReservation().getId(),
        ticket.getTicketNumber(),
        ticket.getStatus().name(),
        ticket.getIssuedAt(),
        ticket.getCheckedInAt(),
        ticket.getCancelledAt());
  }
}
