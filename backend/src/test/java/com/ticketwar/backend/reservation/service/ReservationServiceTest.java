package com.ticketwar.backend.reservation.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static com.ticketwar.backend.support.DomainFixtures.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.service.BookingAccessGrantService;
import com.ticketwar.backend.pricing.service.PricingPolicyService;
import com.ticketwar.backend.pricing.service.PricingQuote;
import com.ticketwar.backend.pricing.service.PromotionCodeService;
import com.ticketwar.backend.pricing.service.PromotionDiscount;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.dto.HoldSeatBatchRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatBatchResponseDto;
import com.ticketwar.backend.reservation.dto.HoldSeatRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatResponseDto;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.now(), ZoneId.systemDefault());

  @Mock private SeatRepository seatRepository;
  @Mock private ReservationRepository reservationRepository;
  @Mock private UserRepository userRepository;
  @Mock private ReservationPolicyService reservationPolicyService;
  @Mock private SeatEventPublisher seatEventPublisher;
  @Mock private ReservationBatchHoldLockService reservationBatchHoldLockService;
  @Mock private AdminAuditLogService adminAuditLogService;
  @Mock private PricingPolicyService pricingPolicyService;
  @Mock private PromotionCodeService promotionCodeService;
  @Mock private BookingAccessGrantService bookingAccessGrantService;
  @Mock private OperationalMetricsPort operationalMetricsPort;

  private ReservationProperties reservationProperties;
  private ReservationService reservationService;

  @BeforeEach
  void setUp() {
    reservationProperties = new ReservationProperties();
    reservationProperties.setHoldSeconds(180);
    reservationProperties.setMaxHoldPerUser(2);
    reservationProperties.setMaxTicketsPerUserPerGame(2);
    reservationProperties.setOpenMinutesBeforeGame(10080);
    reservationProperties.setCloseMinutesBeforeGame(10);
    reservationProperties.setCancellationDeadlineMinutesBeforeGame(30);
    reservationProperties.setCheckoutGraceSeconds(300);

    reservationService =
        new ReservationService(
            seatRepository,
            reservationRepository,
            userRepository,
            reservationProperties,
            reservationPolicyService,
            seatEventPublisher,
            reservationBatchHoldLockService,
            adminAuditLogService,
            pricingPolicyService,
            promotionCodeService,
            bookingAccessGrantService,
            operationalMetricsPort,
            FIXED_CLOCK,
            org.mockito.Mockito.mock(
                com.ticketwar.backend.game.service.SeasonSeatProtectionPort.class));

    lenient()
        .when(userRepository.findByIdForUpdate(anyLong()))
        .thenReturn(
            Optional.of(
                user(10L, "fixture-user@example.com", "$2a$10$fixturefixturefixture", Role.USER)));

    lenient()
        .when(reservationPolicyService.resolveForGame(any(Game.class)))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));
    lenient()
        .when(bookingAccessGrantService.resolveAudienceType(anyLong(), any(Game.class), any()))
        .thenReturn(BookingAudienceType.GENERAL);
    lenient()
        .when(
            pricingPolicyService.quote(
                any(Game.class), any(Seat.class), any(BookingChannel.class), any(TicketType.class)))
        .thenAnswer(
            invocation -> {
              Seat seat = invocation.getArgument(1);
              return new PricingQuote(
                  seat.getPrice(),
                  0,
                  seat.getPrice(),
                  TicketType.ADULT,
                  DiscountType.NONE,
                  null,
                  null);
            });
    lenient().when(promotionCodeService.normalizeCode(any())).thenCallRealMethod();
    lenient()
        .when(
            promotionCodeService.quotePromotion(
                anyLong(),
                any(Game.class),
                any(Seat.class),
                any(BookingChannel.class),
                any(TicketType.class),
                anyInt(),
                any(),
                any()))
        .thenReturn(PromotionDiscount.none());
  }

  @Test
  void hold_shouldCreateReservation_whenSeatIsAvailable() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    HoldSeatRequestDto request = new HoldSeatRequestDto(game.getId(), seat.getId());

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 999L);
              return saved;
            });

    HoldSeatResponseDto response = reservationService.hold(userId, request);

    assertEquals(999L, response.reservationId());
    assertEquals("HELD", response.seatStatus());
    assertNotNull(response.holdExpiresAt());
    assertEquals(SeatStatus.HELD, seat.getStatus());
    verify(seatEventPublisher).publish(any(SeatStatusEvent.class));
  }

  @Test
  void hold_shouldStoreTicketTypePromotionAndDeliverySnapshots() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    HoldSeatRequestDto request =
        new HoldSeatRequestDto(
            game.getId(),
            seat.getId(),
            TicketType.YOUTH,
            "opening10",
            TicketDeliveryMethod.PAPER_PICKUP);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(pricingPolicyService.quote(
            any(Game.class), any(Seat.class), eq(BookingChannel.ONLINE), eq(TicketType.YOUTH)))
        .thenReturn(
            new PricingQuote(
                seat.getPrice(),
                10_000,
                seat.getPrice() - 10_000,
                TicketType.YOUTH,
                DiscountType.FIXED_AMOUNT,
                "청소년 할인",
                7L));
    when(promotionCodeService.quotePromotion(
            eq(userId),
            eq(game),
            eq(seat),
            eq(BookingChannel.ONLINE),
            eq(TicketType.YOUTH),
            eq(seat.getPrice() - 10_000),
            eq("OPENING10"),
            any()))
        .thenReturn(new PromotionDiscount("OPENING10", 5_000));
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation saved = invocation.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", 999L);
              return saved;
            });

    HoldSeatResponseDto response = reservationService.hold(userId, request);

    assertEquals(85_000, response.price());
    assertEquals(100_000, response.basePrice());
    assertEquals(15_000, response.discountAmount());
    assertEquals("YOUTH", response.ticketType());
    assertEquals("청소년 할인", response.pricingPolicyName());
    assertEquals("OPENING10", response.promotionCode());
    assertEquals(5_000, response.promotionDiscountAmount());
    assertEquals("PAPER_PICKUP", response.deliveryMethod());

    ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
    verify(reservationRepository).save(captor.capture());
    Reservation saved = captor.getValue();
    assertEquals(TicketType.YOUTH, saved.getTicketType());
    assertEquals("OPENING10", saved.getPromotionCode());
    assertEquals(5_000, saved.getPromotionDiscountAmountSnapshot());
    assertEquals(TicketDeliveryMethod.PAPER_PICKUP, saved.getDeliveryMethod());
  }

  @Test
  void hold_shouldThrow_whenSeatAlreadyHeldByAnotherUser() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation otherUsersReservation =
        reservation(
            500L, 77L, game, seat, ReservationStatus.HOLDING, OffsetDateTime.now().plusMinutes(3));

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of(otherUsersReservation));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                reservationService.hold(
                    userId, new HoldSeatRequestDto(game.getId(), seat.getId())));
    assertEquals(ReservationErrorCode.SEAT_ALREADY_HELD, exception.getErrorCode());
  }

  @Test
  void hold_shouldThrow_whenBookingNotOpenYet() {
    Long userId = 10L;
    Game game = game(1L);
    ReflectionTestUtils.setField(game, "startsAt", OffsetDateTime.now().plusDays(20));
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                reservationService.hold(
                    userId, new HoldSeatRequestDto(game.getId(), seat.getId())));

    assertEquals(ReservationErrorCode.RESERVATION_BOOKING_NOT_OPEN, exception.getErrorCode());
  }

  @Test
  void hold_shouldThrow_whenBookingClosed() {
    Long userId = 10L;
    Game game = game(1L);
    ReflectionTestUtils.setField(game, "startsAt", OffsetDateTime.now().plusMinutes(5));
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                reservationService.hold(
                    userId, new HoldSeatRequestDto(game.getId(), seat.getId())));

    assertEquals(ReservationErrorCode.RESERVATION_BOOKING_CLOSED, exception.getErrorCode());
  }

  @Test
  void hold_shouldThrow_whenPurchaseLimitExceeded() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(2L);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                reservationService.hold(
                    userId, new HoldSeatRequestDto(game.getId(), seat.getId())));

    assertEquals(
        ReservationErrorCode.RESERVATION_PURCHASE_LIMIT_EXCEEDED, exception.getErrorCode());
  }

  @Test
  void hold_shouldApplyStadiumOverridePolicy_whenPurchaseLimitIsStricterThanDefault() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(1, 10080, 10, 30));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(1L);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                reservationService.hold(
                    userId, new HoldSeatRequestDto(game.getId(), seat.getId())));

    assertEquals(
        ReservationErrorCode.RESERVATION_PURCHASE_LIMIT_EXCEEDED, exception.getErrorCode());
  }

  @Test
  void holdForPayment_shouldReuseExistingReservation_andMarkPaymentPending() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    OffsetDateTime originalExpiry = OffsetDateTime.now().plusSeconds(30);
    Reservation existingReservation =
        reservation(501L, userId, game, seat, ReservationStatus.HOLDING, originalExpiry);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of(existingReservation));

    Reservation result = reservationService.holdForPayment(userId, game.getId(), seat.getId());

    assertEquals(existingReservation, result);
    assertEquals(ReservationStatus.PAYMENT_PENDING, result.getStatus());
    assertTrue(result.getHoldExpiresAt().isAfter(originalExpiry.plusSeconds(200)));
    verify(reservationRepository, never()).save(any(Reservation.class));
  }

  @Test
  void holdForPayment_shouldUpdateCommercialOptions_whenExistingHoldEntersPayment() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    OffsetDateTime originalExpiry = OffsetDateTime.now().plusSeconds(30);
    Reservation existingReservation =
        reservation(501L, userId, game, seat, ReservationStatus.HOLDING, originalExpiry);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of(existingReservation));
    when(pricingPolicyService.quote(game, seat, BookingChannel.ONLINE, TicketType.YOUTH))
        .thenReturn(
            new PricingQuote(
                seat.getPrice(),
                10_000,
                seat.getPrice() - 10_000,
                TicketType.YOUTH,
                DiscountType.FIXED_AMOUNT,
                "청소년 할인",
                7L));
    when(promotionCodeService.quotePromotion(
            eq(userId),
            eq(game),
            eq(seat),
            eq(BookingChannel.ONLINE),
            eq(TicketType.YOUTH),
            eq(seat.getPrice() - 10_000),
            eq("OPENING10"),
            any()))
        .thenReturn(new PromotionDiscount("OPENING10", 5_000));

    Reservation result =
        reservationService.holdForPayment(
            userId,
            game.getId(),
            seat.getId(),
            seat.getPrice(),
            TicketType.YOUTH,
            "opening10",
            TicketDeliveryMethod.PAPER_PICKUP);

    assertEquals(existingReservation, result);
    assertEquals(ReservationStatus.PAYMENT_PENDING, result.getStatus());
    assertEquals(seat.getPrice() - 15_000, result.getPriceSnapshot());
    assertEquals(seat.getPrice(), result.getBasePriceSnapshot());
    assertEquals(15_000, result.getDiscountAmountSnapshot());
    assertEquals(TicketType.YOUTH, result.getTicketType());
    assertEquals("청소년 할인", result.getPricingPolicyName());
    assertEquals("OPENING10", result.getPromotionCode());
    assertEquals(5_000, result.getPromotionDiscountAmountSnapshot());
    assertEquals(TicketDeliveryMethod.PAPER_PICKUP, result.getDeliveryMethod());
    verify(reservationRepository, never()).save(any(Reservation.class));
  }

  @Test
  void holdForPayment_shouldNotExtend_whenAlreadyPaymentPending() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    OffsetDateTime originalExpiry = OffsetDateTime.now().plusSeconds(40);
    Reservation existingReservation =
        reservation(502L, userId, game, seat, ReservationStatus.PAYMENT_PENDING, originalExpiry);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of(existingReservation));

    Reservation result = reservationService.holdForPayment(userId, game.getId(), seat.getId());

    assertEquals(existingReservation, result);
    assertEquals(ReservationStatus.PAYMENT_PENDING, result.getStatus());
    assertEquals(originalExpiry, result.getHoldExpiresAt());
    verify(reservationRepository, never()).save(any(Reservation.class));
  }

  @Test
  void holdForPayment_shouldCreateReservation_withCheckoutGraceExpiry() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(102L, game, SeatStatus.AVAILABLE);
    reservationProperties.setCheckoutGraceSeconds(45);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation saved = invocation.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", 1000L);
              return saved;
            });

    OffsetDateTime before = OffsetDateTime.now();
    Reservation result = reservationService.holdForPayment(userId, game.getId(), seat.getId());
    OffsetDateTime after = OffsetDateTime.now();

    assertEquals(ReservationStatus.PAYMENT_PENDING, result.getStatus());
    assertTrue(result.getHoldExpiresAt().isAfter(before.plusSeconds(40)));
    assertTrue(result.getHoldExpiresAt().isBefore(after.plusSeconds(50)));
    assertEquals(SeatStatus.HELD, seat.getStatus());
  }

  @Test
  void hold_shouldStorePricingSnapshot_whenPricingPolicyApplies() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(bookingAccessGrantService.resolveAudienceType(
            eq(userId), eq(game), any(OffsetDateTime.class)))
        .thenReturn(BookingAudienceType.SEASON_TICKET_HOLDER);
    when(pricingPolicyService.quote(game, seat, BookingChannel.ONLINE, TicketType.ADULT))
        .thenReturn(
            new PricingQuote(
                120000, 20000, 100000, TicketType.ADULT, DiscountType.FIXED_AMOUNT, "시즌권 할인", 1L));
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation saved = invocation.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", 1002L);
              return saved;
            });

    reservationService.hold(userId, new HoldSeatRequestDto(game.getId(), seat.getId()));

    ArgumentCaptor<Reservation> reservationCaptor = ArgumentCaptor.forClass(Reservation.class);
    verify(reservationRepository).save(reservationCaptor.capture());
    Reservation savedReservation = reservationCaptor.getValue();
    assertEquals(100000, savedReservation.getPriceSnapshot());
    assertEquals(120000, savedReservation.getBasePriceSnapshot());
    assertEquals(20000, savedReservation.getDiscountAmountSnapshot());
    assertEquals("시즌권 할인", savedReservation.getPricingPolicyName());
  }

  @Test
  void holdForPayment_shouldUseMinimumOneSecondGrace_whenConfiguredZero() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(103L, game, SeatStatus.AVAILABLE);
    reservationProperties.setCheckoutGraceSeconds(0);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation saved = invocation.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", 1001L);
              return saved;
            });

    OffsetDateTime fixedNow = OffsetDateTime.now(FIXED_CLOCK);
    Reservation result = reservationService.holdForPayment(userId, game.getId(), seat.getId());

    assertEquals(ReservationStatus.PAYMENT_PENDING, result.getStatus());
    assertEquals(fixedNow.plusSeconds(1), result.getHoldExpiresAt());
  }

  @Test
  void holdForPayment_shouldThrowPriceChanged_withoutChangingSeat_whenExpectedPriceDiffers() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(104L, game, SeatStatus.AVAILABLE);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(pricingPolicyService.quote(game, seat, BookingChannel.ONLINE, TicketType.ADULT))
        .thenReturn(
            new PricingQuote(
                120000, 20000, 100000, TicketType.ADULT, DiscountType.FIXED_AMOUNT, "가격 정책", 1L));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> reservationService.holdForPayment(userId, game.getId(), seat.getId(), 90000));

    assertEquals(ReservationErrorCode.RESERVATION_PRICE_CHANGED, exception.getErrorCode());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    verify(reservationRepository, never()).save(any(Reservation.class));
  }

  @Test
  void holdBatch_shouldCreateReservationsAtomically_whenSeatsAvailable() {
    Long userId = 10L;
    Game game = game(1L);
    Seat firstSeat = seat(101L, game, SeatStatus.AVAILABLE);
    Seat secondSeat = seat(102L, game, SeatStatus.AVAILABLE);
    HoldSeatBatchRequestDto request =
        new HoldSeatBatchRequestDto(game.getId(), List.of(102L, 101L));
    ReservationBatchHoldLockHandle lockHandle =
        new ReservationBatchHoldLockHandle(
            "token-1", List.of("reservation:hold:lock:1:101", "reservation:hold:lock:1:102"));

    when(reservationBatchHoldLockService.acquireAllOrThrow(game.getId(), List.of(102L, 101L)))
        .thenReturn(lockHandle);
    when(seatRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(firstSeat));
    when(seatRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(secondSeat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation saved = invocation.getArgument(0);
              if (saved.getSeat().getId().equals(101L)) {
                ReflectionTestUtils.setField(saved, "id", 9001L);
              } else {
                ReflectionTestUtils.setField(saved, "id", 9002L);
              }
              return saved;
            });

    HoldSeatBatchResponseDto response = reservationService.holdBatch(userId, request);

    assertEquals(game.getId(), response.gameId());
    assertEquals(2, response.holds().size());
    assertEquals(
        List.of(102L, 101L), response.holds().stream().map(HoldSeatResponseDto::seatId).toList());
    assertEquals(SeatStatus.HELD, firstSeat.getStatus());
    assertEquals(SeatStatus.HELD, secondSeat.getStatus());
    verify(reservationBatchHoldLockService).release(lockHandle);
    verify(seatEventPublisher, times(2)).publish(any(SeatStatusEvent.class));
  }

  @Test
  void holdBatch_shouldFailAll_whenAnySeatAlreadyHeldByAnotherUser() {
    Long userId = 10L;
    Game game = game(1L);
    Seat firstSeat = seat(101L, game, SeatStatus.AVAILABLE);
    Seat secondSeat = seat(102L, game, SeatStatus.HELD);
    Reservation otherUsersReservation =
        reservation(
            500L,
            77L,
            game,
            secondSeat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().plusMinutes(3));
    HoldSeatBatchRequestDto request =
        new HoldSeatBatchRequestDto(game.getId(), List.of(101L, 102L));
    ReservationBatchHoldLockHandle lockHandle =
        new ReservationBatchHoldLockHandle(
            "token-2", List.of("reservation:hold:lock:1:101", "reservation:hold:lock:1:102"));

    when(reservationBatchHoldLockService.acquireAllOrThrow(game.getId(), List.of(101L, 102L)))
        .thenReturn(lockHandle);
    when(seatRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(firstSeat));
    when(seatRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(secondSeat));
    when(reservationRepository.findActiveSeatHolds(eq(101L), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.findActiveSeatHolds(eq(102L), anyList(), any()))
        .thenReturn(List.of(otherUsersReservation));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> reservationService.holdBatch(userId, request));

    assertEquals(ReservationErrorCode.SEAT_ALREADY_HELD, exception.getErrorCode());
    assertEquals(SeatStatus.AVAILABLE, firstSeat.getStatus());
    assertEquals(SeatStatus.HELD, secondSeat.getStatus());
    verify(reservationRepository, never()).save(any(Reservation.class));
    verify(reservationBatchHoldLockService).release(lockHandle);
  }

  @Test
  void holdBatch_shouldThrowHoldLimitExceeded_whenNewSeatsExceedLimit() {
    Long userId = 10L;
    Game game = game(1L);
    Seat firstSeat = seat(101L, game, SeatStatus.AVAILABLE);
    Seat secondSeat = seat(102L, game, SeatStatus.AVAILABLE);
    HoldSeatBatchRequestDto request =
        new HoldSeatBatchRequestDto(game.getId(), List.of(101L, 102L));
    ReservationBatchHoldLockHandle lockHandle =
        new ReservationBatchHoldLockHandle(
            "token-3", List.of("reservation:hold:lock:1:101", "reservation:hold:lock:1:102"));

    when(reservationBatchHoldLockService.acquireAllOrThrow(game.getId(), List.of(101L, 102L)))
        .thenReturn(lockHandle);
    when(seatRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(firstSeat));
    when(seatRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(secondSeat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(1L);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> reservationService.holdBatch(userId, request));

    assertEquals(ReservationErrorCode.HOLD_LIMIT_EXCEEDED, exception.getErrorCode());
    verify(reservationRepository, never()).save(any(Reservation.class));
    verify(reservationBatchHoldLockService).release(lockHandle);
  }

  @Test
  void releaseHold_shouldCancelReservation_andReleaseSeat() {
    Long userId = 10L;
    Long reservationId = 700L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation ownedReservation =
        reservation(
            reservationId,
            userId,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().plusMinutes(2));

    when(reservationRepository.findByIdForUpdate(reservationId))
        .thenReturn(Optional.of(ownedReservation));
    when(reservationRepository.findSeatIdByReservationId(reservationId))
        .thenReturn(Optional.of(seat.getId()));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    reservationService.releaseHold(userId, reservationId);

    assertEquals(ReservationStatus.CANCELLED, ownedReservation.getStatus());
    assertNotNull(ownedReservation.getCancelledAt());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPublisher).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_RELEASED, eventCaptor.getValue().eventType());
  }

  @Test
  void releaseHold_shouldThrow_whenCancellationDeadlinePassed() {
    Long userId = 10L;
    Long reservationId = 701L;
    Game game = game(1L);
    ReflectionTestUtils.setField(game, "startsAt", OffsetDateTime.now().plusMinutes(20));
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            reservationId,
            userId,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().plusMinutes(2));

    when(reservationRepository.findByIdForUpdate(reservationId))
        .thenReturn(Optional.of(reservation));
    when(reservationRepository.findSeatIdByReservationId(reservationId))
        .thenReturn(Optional.of(seat.getId()));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> reservationService.releaseHold(userId, reservationId));

    assertEquals(
        ReservationErrorCode.RESERVATION_CANCELLATION_DEADLINE_PASSED, exception.getErrorCode());
  }

  @Test
  void hold_shouldThrowSeatAlreadyHeld_whenUniqueConstraintConflictsAtSaveTime() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.countTicketUsageByUserAndGame(
            anyLong(), anyLong(), anyList(), any(), any()))
        .thenReturn(0L);
    when(reservationRepository.save(any(Reservation.class)))
        .thenThrow(
            new DataIntegrityViolationException(
                "duplicate key value violates unique constraint uq_reservations_active_or_confirmed_per_seat"));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                reservationService.hold(
                    userId, new HoldSeatRequestDto(game.getId(), seat.getId())));

    assertEquals(ReservationErrorCode.SEAT_ALREADY_HELD, exception.getErrorCode());
  }

  @Test
  void expireHolds_shouldExpireReservations_andReleaseSeats() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation expiredReservation =
        reservation(
            801L,
            userId,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().minusMinutes(1));

    when(reservationRepository.findExpiredReservationIds(anyList(), any(), any()))
        .thenReturn(List.of(expiredReservation.getId()));
    when(reservationRepository.findSeatIdByReservationId(expiredReservation.getId()))
        .thenReturn(Optional.of(seat.getId()));
    when(reservationRepository.findByIdForUpdate(expiredReservation.getId()))
        .thenReturn(Optional.of(expiredReservation));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    int expiredCount = reservationService.expireHolds();

    assertEquals(1, expiredCount);
    assertEquals(ReservationStatus.EXPIRED, expiredReservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPublisher).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_HOLD_EXPIRED, eventCaptor.getValue().eventType());
  }

  @Test
  void forceReleaseByAdmin_shouldCancelHoldingReservation_andReleaseSeat() {
    Long adminId = 1L;
    Long reservationId = 900L;
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            reservationId,
            userId,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().plusMinutes(3));

    when(reservationRepository.findByIdForUpdate(reservationId))
        .thenReturn(Optional.of(reservation));
    when(reservationRepository.findSeatIdByReservationId(reservationId))
        .thenReturn(Optional.of(seat.getId()));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    var response = reservationService.forceReleaseByAdmin(adminId, reservationId, "운영자 수동 해제");

    assertEquals(adminId, response.adminId());
    assertEquals("CANCELLED", response.reservationStatus());
    assertEquals("AVAILABLE", response.seatStatus());
    assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    verify(seatEventPublisher).publish(any(SeatStatusEvent.class));
    verify(adminAuditLogService)
        .record(
            adminId,
            "OPS_ADMIN",
            "ADMIN_RESERVATION_FORCE_RELEASE",
            "RESERVATION",
            String.valueOf(reservationId),
            "운영자 수동 해제",
            "ONLINE",
            "GAME",
            String.valueOf(game.getId()));
  }

  @Test
  void forceReleaseByAdmin_shouldFailPaymentPendingReservation_andReleaseSeat() {
    Long adminId = 1L;
    Long reservationId = 901L;
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            reservationId,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(3));

    when(reservationRepository.findByIdForUpdate(reservationId))
        .thenReturn(Optional.of(reservation));
    when(reservationRepository.findSeatIdByReservationId(reservationId))
        .thenReturn(Optional.of(seat.getId()));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    var response = reservationService.forceReleaseByAdmin(adminId, reservationId, "결제 타임아웃 강제 복구");

    assertEquals("FAILED", response.reservationStatus());
    assertEquals("AVAILABLE", response.seatStatus());
    assertEquals(ReservationStatus.FAILED, reservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    assertEquals("ADMIN_FORCE_RELEASE: 결제 타임아웃 강제 복구", reservation.getFailureReason());
  }

  @Test
  void forceReleaseByAdmin_shouldThrowWhenReservationAlreadyConfirmed() {
    Long adminId = 1L;
    Long reservationId = 902L;
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            reservationId,
            userId,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(3));

    when(reservationRepository.findByIdForUpdate(reservationId))
        .thenReturn(Optional.of(reservation));
    when(reservationRepository.findSeatIdByReservationId(reservationId))
        .thenReturn(Optional.of(seat.getId()));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> reservationService.forceReleaseByAdmin(adminId, reservationId, "잘못된 요청"));

    assertEquals(ReservationErrorCode.RESERVATION_NOT_CANCELLABLE, exception.getErrorCode());
  }
}
