package com.ticketwar.backend.resale.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.pricing.service.BookingAccessGrantService;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import com.ticketwar.backend.resale.config.ResaleProperties;
import com.ticketwar.backend.resale.dto.ResaleWaitlistRegisterRequestDto;
import com.ticketwar.backend.resale.entity.ResaleOffer;
import com.ticketwar.backend.resale.entity.ResaleOfferStatus;
import com.ticketwar.backend.resale.entity.ResaleWaitlistEntry;
import com.ticketwar.backend.resale.entity.ResaleWaitlistStatus;
import com.ticketwar.backend.resale.exception.ResaleErrorCode;
import com.ticketwar.backend.resale.repository.ResaleOfferRepository;
import com.ticketwar.backend.resale.repository.ResaleWaitlistEntryRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ResaleServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), ZoneOffset.UTC);
  private static final OffsetDateTime NOW = OffsetDateTime.now(FIXED_CLOCK);

  @Mock private GameRepository gameRepository;
  @Mock private SeatRepository seatRepository;
  @Mock private ReservationRepository reservationRepository;
  @Mock private ReservationPolicyService reservationPolicyService;
  @Mock private BookingAccessGrantService bookingAccessGrantService;
  @Mock private ResaleWaitlistEntryRepository waitlistEntryRepository;
  @Mock private ResaleOfferRepository resaleOfferRepository;
  @Mock private NotificationRequestPort notificationRequestPort;
  @Mock private SeatEventPublisher seatEventPublisher;

  private ResaleService resaleService;

  @BeforeEach
  void setUp() {
    ResaleProperties resaleProperties = new ResaleProperties();
    resaleProperties.setOfferTtlSeconds(7200);
    resaleProperties.setOfferExpireBatchSize(100);
    resaleService =
        new ResaleService(
            gameRepository,
            seatRepository,
            reservationRepository,
            reservationPolicyService,
            bookingAccessGrantService,
            waitlistEntryRepository,
            resaleOfferRepository,
            resaleProperties,
            notificationRequestPort,
            seatEventPublisher,
            FIXED_CLOCK);
  }

  @Test
  void register_shouldRejectDuplicateActiveWaitlist() {
    Game game = game(1L);
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
    when(waitlistEntryRepository.existsActiveByUserAndScope(
            10L, 1L, null, List.of(ResaleWaitlistStatus.WAITING, ResaleWaitlistStatus.OFFERED)))
        .thenReturn(true);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                resaleService.register(
                    10L, new ResaleWaitlistRegisterRequestDto(1L, null, null, null)));

    assertEquals(ResaleErrorCode.RESALE_WAITLIST_ALREADY_EXISTS, exception.getErrorCode());
  }

  @Test
  void getMyWaitlist_shouldReturnEmptyListWithoutOfferLookup_whenNoEntries() {
    when(waitlistEntryRepository.findMyEntries(10L)).thenReturn(List.of());

    var response = resaleService.getMyWaitlist(10L);

    assertEquals(0, response.entries().size());
  }

  @Test
  void issueOfferForReleasedSeat_shouldHoldSeatForNextWaiter() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    ResaleWaitlistEntry entry = new ResaleWaitlistEntry(20L, game, seat, null, null, 0);
    ReflectionTestUtils.setField(entry, "id", 300L);

    when(waitlistEntryRepository.findNextWaitingForSeat(
            1L, 101L, "A", seat.getGrade(), PageRequest.of(0, 1)))
        .thenReturn(List.of(entry));
    when(resaleOfferRepository.save(any(ResaleOffer.class)))
        .thenAnswer(
            invocation -> {
              ResaleOffer offer = invocation.getArgument(0);
              ReflectionTestUtils.setField(offer, "id", 900L);
              return offer;
            });

    boolean issued = resaleService.issueOfferForReleasedSeat(seat);

    assertEquals(true, issued);
    assertEquals(SeatStatus.ADMIN_HELD, seat.getStatus());
    assertEquals(ResaleWaitlistStatus.OFFERED, entry.getStatus());
    ArgumentCaptor<ResaleOffer> offerCaptor = ArgumentCaptor.forClass(ResaleOffer.class);
    verify(resaleOfferRepository).save(offerCaptor.capture());
    assertEquals(20L, offerCaptor.getValue().getUserId());
    assertEquals(ResaleOfferStatus.OFFERED, offerCaptor.getValue().getStatus());
    assertEquals(NOW, offerCaptor.getValue().getOfferedAt());
    assertEquals(NOW.plusHours(2), offerCaptor.getValue().getExpiresAt());
    verify(notificationRequestPort).notifyResaleOfferIssued(offerCaptor.getValue());
  }

  @Test
  void acceptOfferForPayment_shouldCreateResalePaymentPendingReservation() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.ADMIN_HELD);
    ResaleWaitlistEntry entry = new ResaleWaitlistEntry(20L, game, seat, null, null, 0);
    ReflectionTestUtils.setField(entry, "id", 300L);
    entry.markOffered();
    ResaleOffer offer =
        new ResaleOffer(
            entry, 20L, game, seat, OffsetDateTime.now(), OffsetDateTime.now().plusHours(2));
    ReflectionTestUtils.setField(offer, "id", 900L);
    OffsetDateTime checkoutExpiresAt = OffsetDateTime.now().plusMinutes(5);

    when(resaleOfferRepository.findByIdForUpdate(900L)).thenReturn(Optional.of(offer));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));
    when(reservationRepository.countTicketUsageByUserAndGame(
            eq(20L),
            eq(1L),
            eq(List.of(ReservationStatus.HOLDING, ReservationStatus.PAYMENT_PENDING)),
            eq(ReservationStatus.CONFIRMED),
            any(OffsetDateTime.class)))
        .thenReturn(0L);
    when(seatRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(seat));
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation reservation = invocation.getArgument(0);
              ReflectionTestUtils.setField(reservation, "id", 500L);
              return reservation;
            });

    Reservation reservation = resaleService.acceptOfferForPayment(20L, 900L, checkoutExpiresAt);

    assertEquals(ReservationStatus.PAYMENT_PENDING, reservation.getStatus());
    assertEquals(BookingChannel.RESALE, reservation.getBookingChannel());
    assertEquals(seat.getPrice(), reservation.getPriceSnapshot());
    assertEquals(SeatStatus.HELD, seat.getStatus());
    assertEquals(ResaleOfferStatus.ACCEPTED, offer.getStatus());
    assertEquals(ResaleWaitlistStatus.FULFILLED, entry.getStatus());
    verify(notificationRequestPort).notifyResaleOfferAccepted(offer);
    verify(seatEventPublisher).publish(any(SeatStatusEvent.class));
  }

  @Test
  void acceptOfferForPayment_shouldRejectWhenPurchaseLimitExceeded() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.ADMIN_HELD);
    ResaleWaitlistEntry entry = new ResaleWaitlistEntry(20L, game, seat, null, null, 0);
    ReflectionTestUtils.setField(entry, "id", 300L);
    entry.markOffered();
    ResaleOffer offer =
        new ResaleOffer(
            entry, 20L, game, seat, OffsetDateTime.now(), OffsetDateTime.now().plusHours(2));
    ReflectionTestUtils.setField(offer, "id", 900L);

    when(resaleOfferRepository.findByIdForUpdate(900L)).thenReturn(Optional.of(offer));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));
    when(reservationRepository.countTicketUsageByUserAndGame(
            eq(20L),
            eq(1L),
            eq(List.of(ReservationStatus.HOLDING, ReservationStatus.PAYMENT_PENDING)),
            eq(ReservationStatus.CONFIRMED),
            any(OffsetDateTime.class)))
        .thenReturn(2L);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                resaleService.acceptOfferForPayment(
                    20L, 900L, OffsetDateTime.now().plusMinutes(5)));

    assertEquals(
        ReservationErrorCode.RESERVATION_PURCHASE_LIMIT_EXCEEDED, exception.getErrorCode());
  }

  @Test
  void releaseAcceptedOfferForPaymentAbandonment_shouldReopenAcceptedEntryForRetry() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    ResaleWaitlistEntry acceptedEntry = new ResaleWaitlistEntry(20L, game, seat, null, null, 0);
    ReflectionTestUtils.setField(acceptedEntry, "id", 300L);
    acceptedEntry.markOffered();
    Reservation reservation =
        new Reservation(
            20L,
            game,
            seat,
            ReservationStatus.FAILED,
            null,
            BookingChannel.RESALE,
            seat.getPrice());
    ReflectionTestUtils.setField(reservation, "id", 500L);
    ResaleOffer acceptedOffer =
        new ResaleOffer(
            acceptedEntry,
            20L,
            game,
            seat,
            OffsetDateTime.now(),
            OffsetDateTime.now().plusHours(2));
    acceptedOffer.accept(reservation, OffsetDateTime.now());
    ReflectionTestUtils.setField(acceptedOffer, "id", 900L);
    when(resaleOfferRepository.findAcceptedByReservationIdForUpdate(500L))
        .thenReturn(Optional.of(acceptedOffer));
    when(waitlistEntryRepository.findNextWaitingForSeat(
            1L, 101L, "A", seat.getGrade(), PageRequest.of(0, 1)))
        .thenReturn(List.of(acceptedEntry));
    when(resaleOfferRepository.save(any(ResaleOffer.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    boolean reassigned = resaleService.releaseAcceptedOfferForPaymentAbandonment(reservation);

    assertEquals(true, reassigned);
    assertEquals(ResaleOfferStatus.CANCELED, acceptedOffer.getStatus());
    assertEquals(ResaleWaitlistStatus.OFFERED, acceptedEntry.getStatus());
    assertEquals(1, acceptedEntry.getPaymentRetryCount());
    assertEquals(SeatStatus.ADMIN_HELD, seat.getStatus());
  }
}
