package com.ticketwar.backend.ticket.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static com.ticketwar.backend.support.DomainFixtures.ticket;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.dto.TicketGiftRequestDto;
import com.ticketwar.backend.ticket.dto.TicketListResponseDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
import com.ticketwar.backend.ticket.entity.TicketGiftStatus;
import com.ticketwar.backend.ticket.entity.TicketStatus;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import com.ticketwar.backend.user.entity.User;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.now(), ZoneId.systemDefault());

  @Mock private TicketRepository ticketRepository;
  @Mock private TicketQrCodec ticketQrCodec;
  @Mock private NotificationRequestPort notificationRequestPort;
  @Mock private UserRepository userRepository;

  private TicketService ticketService;

  @BeforeEach
  void setUp() {
    ticketService =
        new TicketService(
            ticketRepository, ticketQrCodec, notificationRequestPort, userRepository, FIXED_CLOCK);
  }

  @Test
  void issueForPaymentSuccess_shouldCreateTicket_whenNotExists() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            501L,
            10L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(701L, reservation, "pay_ticket_1", "idem-ticket-1", 120000, PaymentStatus.SUCCESS);

    when(ticketRepository.findByPaymentId(701L)).thenReturn(Optional.empty());
    when(ticketRepository.save(any(Ticket.class)))
        .thenAnswer(
            invocation -> {
              Ticket saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 900L);
              return saved;
            });

    Ticket issued = ticketService.issueForPaymentSuccess(payment);

    assertNotNull(issued.getId());
    assertNotNull(issued.getTicketNumber());
    assertEquals(TicketDeliveryMethod.MOBILE_QR, issued.getDeliveryMethod());
    assertEquals(TicketStatus.ISSUED, issued.getStatus());
    verify(ticketRepository).save(any(Ticket.class));
    verify(notificationRequestPort).notifyTicketIssued(payment, issued);
  }

  @Test
  void issueForPaymentSuccess_shouldReturnExistingTicket_whenAlreadyIssued() {
    Game game = game(1L);
    Seat seat = seat(102L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            502L,
            10L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(702L, reservation, "pay_ticket_2", "idem-ticket-2", 120000, PaymentStatus.SUCCESS);
    Ticket existing =
        ticket(901L, reservation, payment, "tk_existing", "nonce-existing", TicketStatus.ISSUED);

    when(ticketRepository.findByPaymentId(702L)).thenReturn(Optional.of(existing));

    Ticket result = ticketService.issueForPaymentSuccess(payment);

    assertEquals(901L, result.getId());
    assertEquals("tk_existing", result.getTicketNumber());
  }

  @Test
  void issueForPaymentSuccess_shouldCreatePaperTicketForBoxOfficeReservation() {
    Game game = game(1L);
    Seat seat = seat(103L, game, SeatStatus.BOOKED);
    Reservation reservation =
        new Reservation(
            10L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            null,
            BookingChannel.BOX_OFFICE,
            BookingAudienceType.GENERAL,
            120000);
    org.springframework.test.util.ReflectionTestUtils.setField(reservation, "id", 503L);
    Payment payment =
        payment(
            703L, reservation, "pay_ticket_box", "idem-ticket-box", 120000, PaymentStatus.SUCCESS);

    when(ticketRepository.findByPaymentId(703L)).thenReturn(Optional.empty());
    when(ticketRepository.save(any(Ticket.class)))
        .thenAnswer(
            invocation -> {
              Ticket saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 902L);
              return saved;
            });

    Ticket issued = ticketService.issueForPaymentSuccess(payment);

    assertEquals(TicketDeliveryMethod.BOX_OFFICE_PAPER, issued.getDeliveryMethod());
    assertEquals(false, issued.supportsMobileQr());
  }

  @Test
  void verifyAndCheckIn_shouldMarkCheckedIn_whenTokenValid() {
    Game game = game(1L);
    Seat seat = seat(104L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            504L,
            20L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(704L, reservation, "pay_ticket_3", "idem-ticket-3", 120000, PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(903L, reservation, payment, "tk_issue_1", "nonce-issue-1", TicketStatus.ISSUED);

    when(ticketQrCodec.decodeAndValidate("qr-token"))
        .thenReturn(new TicketQrCodec.TicketQrPayload(1, "tk_issue_1", "nonce-issue-1"));
    when(ticketRepository.findByTicketNumberForUpdate("tk_issue_1"))
        .thenReturn(Optional.of(issued));

    TicketVerifyResponseDto response = ticketService.verifyAndCheckIn(99L, "qr-token", "GATE-A");

    assertEquals(true, response.verified());
    assertEquals("CHECKED_IN", response.status());
    assertEquals("GATE-A", response.gate());
    assertNotNull(response.checkedInAt());
  }

  @Test
  void verifyAndCheckIn_shouldThrowWhenAlreadyCheckedIn() {
    Game game = game(1L);
    Seat seat = seat(104L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            504L,
            20L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(704L, reservation, "pay_ticket_4", "idem-ticket-4", 120000, PaymentStatus.SUCCESS);
    Ticket checkedIn =
        ticket(
            903L, reservation, payment, "tk_checked_in", "nonce-checked", TicketStatus.CHECKED_IN);

    when(ticketQrCodec.decodeAndValidate("qr-token"))
        .thenReturn(new TicketQrCodec.TicketQrPayload(1, "tk_checked_in", "nonce-checked"));
    when(ticketRepository.findByTicketNumberForUpdate("tk_checked_in"))
        .thenReturn(Optional.of(checkedIn));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> ticketService.verifyAndCheckIn(99L, "qr-token", "GATE-A"));

    assertEquals(TicketErrorCode.TICKET_ALREADY_CHECKED_IN, exception.getErrorCode());
  }

  @Test
  void verifyAndCheckIn_shouldRejectPaperTicketEvenWhenQrPayloadMatches() {
    Game game = game(1L);
    Seat seat = seat(121L, game, SeatStatus.BOOKED);
    Reservation reservation =
        new Reservation(
            20L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            null,
            BookingChannel.BOX_OFFICE,
            BookingAudienceType.GENERAL,
            120000);
    org.springframework.test.util.ReflectionTestUtils.setField(reservation, "id", 521L);
    Payment payment =
        payment(
            721L,
            reservation,
            "pay_ticket_paper_verify",
            "idem-ticket-paper-verify",
            120000,
            PaymentStatus.SUCCESS);
    Ticket paperTicket =
        ticket(
            921L,
            reservation,
            payment,
            "tk_paper_verify",
            "nonce-paper-verify",
            TicketStatus.ISSUED);

    when(ticketQrCodec.decodeAndValidate("paper-qr-token"))
        .thenReturn(new TicketQrCodec.TicketQrPayload(1, "tk_paper_verify", "nonce-paper-verify"));
    when(ticketRepository.findByTicketNumberForUpdate("tk_paper_verify"))
        .thenReturn(Optional.of(paperTicket));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> ticketService.verifyAndCheckIn(99L, "paper-qr-token", "GATE-A"));

    assertEquals(TicketErrorCode.TICKET_QR_INVALID, exception.getErrorCode());
    assertEquals(TicketStatus.ISSUED, paperTicket.getStatus());
  }

  @Test
  void cancelIssuedTicketByPayment_shouldMarkCancelled_whenTicketExists() {
    Game game = game(1L);
    Seat seat = seat(105L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            505L,
            21L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(705L, reservation, "pay_ticket_5", "idem-ticket-5", 120000, PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(904L, reservation, payment, "tk_cancel_1", "nonce-cancel-1", TicketStatus.ISSUED);

    when(ticketRepository.findByPaymentId(705L)).thenReturn(Optional.of(issued));

    ticketService.cancelIssuedTicketByPayment(payment, "user cancel", "USER", 21L);

    assertEquals(TicketStatus.CANCELLED, issued.getStatus());
    assertNotNull(issued.getCancelledAt());
  }

  @Test
  void getMyTickets_shouldReturnSignedTokenOnlyForIssuedMobileQrTicket() {
    Game game = game(1L);
    Seat issuedSeat = seat(106L, game, SeatStatus.BOOKED);
    Reservation issuedReservation =
        reservation(
            506L,
            30L,
            game,
            issuedSeat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment issuedPayment =
        payment(
            706L,
            issuedReservation,
            "pay_ticket_6",
            "idem-ticket-6",
            120000,
            PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(
            905L,
            issuedReservation,
            issuedPayment,
            "tk_list_1",
            "nonce-list-1",
            TicketStatus.ISSUED);

    Seat checkedSeat = seat(107L, game, SeatStatus.BOOKED);
    Reservation checkedReservation =
        reservation(
            507L,
            30L,
            game,
            checkedSeat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment checkedPayment =
        payment(
            707L,
            checkedReservation,
            "pay_ticket_7",
            "idem-ticket-7",
            120000,
            PaymentStatus.SUCCESS);
    Ticket checked =
        ticket(
            906L,
            checkedReservation,
            checkedPayment,
            "tk_list_2",
            "nonce-list-2",
            TicketStatus.CHECKED_IN);

    Seat paperSeat = seat(108L, game, SeatStatus.BOOKED);
    Reservation paperReservation =
        new Reservation(
            30L,
            game,
            paperSeat,
            ReservationStatus.CONFIRMED,
            null,
            BookingChannel.BOX_OFFICE,
            BookingAudienceType.GENERAL,
            120000);
    org.springframework.test.util.ReflectionTestUtils.setField(paperReservation, "id", 508L);
    Payment paperPayment =
        payment(
            708L,
            paperReservation,
            "pay_ticket_paper",
            "idem-ticket-paper",
            120000,
            PaymentStatus.SUCCESS);
    Ticket paper =
        ticket(
            907L,
            paperReservation,
            paperPayment,
            "tk_list_paper",
            "nonce-list-paper",
            TicketStatus.ISSUED);

    when(ticketRepository.findByUserId(30L)).thenReturn(List.of(issued, checked, paper));
    when(ticketQrCodec.encode(any(TicketQrCodec.TicketQrPayload.class)))
        .thenReturn("signed-qr-token");

    TicketListResponseDto response = ticketService.getMyTickets(30L);

    assertEquals(3, response.tickets().size());
    assertEquals("signed-qr-token", response.tickets().get(0).qrToken());
    assertNull(response.tickets().get(1).qrToken());
    assertEquals("BOX_OFFICE_PAPER", response.tickets().get(2).deliveryMethod());
    assertNull(response.tickets().get(2).qrToken());
  }

  @Test
  void giftTicket_shouldCreatePendingGiftRequestWithoutTransferringOwnershipOrReturningQrToken() {
    Game game = game(1L);
    Seat seat = seat(108L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            508L,
            40L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(708L, reservation, "pay_ticket_8", "idem-ticket-8", 120000, PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(907L, reservation, payment, "tk_gift_1", "nonce-gift-1", TicketStatus.ISSUED);
    User recipient = new User("friend@example.com", "encoded", Role.USER);
    org.springframework.test.util.ReflectionTestUtils.setField(recipient, "id", 41L);

    when(ticketRepository.findByTicketNumberForUpdate("tk_gift_1")).thenReturn(Optional.of(issued));
    when(userRepository.findByEmail("friend@example.com")).thenReturn(Optional.of(recipient));
    var response =
        ticketService.giftTicket(
            40L, "tk_gift_1", new TicketGiftRequestDto("friend@example.com", "즐겁게 보고 와!"));

    assertEquals(40L, reservation.getUserId());
    assertEquals(40L, issued.getCurrentOwnerUserId());
    assertEquals("nonce-gift-1", issued.getQrNonce());
    assertEquals(false, response.gifted());
    assertEquals(40L, response.giftedFromUserId());
    assertEquals(41L, response.giftedToUserId());
    assertEquals("PENDING", response.giftStatus());
    assertEquals(TicketGiftStatus.PENDING, issued.getGiftStatus());
    assertNotNull(response.giftRequestedAt());
    assertNotNull(response.giftExpiresAt());
    assertNull(response.giftedAt());
    assertEquals("즐겁게 보고 와!", response.giftMessage());
    assertEquals(true, response.canRevokeGift());
    assertNull(response.qrToken());
    verify(ticketQrCodec, never()).encode(any(TicketQrCodec.TicketQrPayload.class));
    verify(notificationRequestPort).notifyTicketGiftRequested(issued, 40L, 41L);
  }

  @Test
  void giftTicket_shouldRejectCheckedInTicket() {
    Game game = game(1L);
    Seat seat = seat(109L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            509L,
            40L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(709L, reservation, "pay_ticket_9", "idem-ticket-9", 120000, PaymentStatus.SUCCESS);
    Ticket checkedIn =
        ticket(
            908L, reservation, payment, "tk_gift_checked", "nonce-gift-2", TicketStatus.CHECKED_IN);

    when(ticketRepository.findByTicketNumberForUpdate("tk_gift_checked"))
        .thenReturn(Optional.of(checkedIn));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                ticketService.giftTicket(
                    40L, "tk_gift_checked", new TicketGiftRequestDto("friend@example.com", "선물")));

    assertEquals(TicketErrorCode.TICKET_NOT_GIFTABLE, exception.getErrorCode());
  }

  @Test
  void giftTicket_shouldRejectPaperTicket() {
    Game game = game(1L);
    Seat seat = seat(120L, game, SeatStatus.BOOKED);
    Reservation reservation =
        new Reservation(
            40L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            null,
            BookingChannel.BOX_OFFICE,
            BookingAudienceType.GENERAL,
            120000);
    org.springframework.test.util.ReflectionTestUtils.setField(reservation, "id", 520L);
    Payment payment =
        payment(
            720L,
            reservation,
            "pay_ticket_paper_gift",
            "idem-ticket-paper-gift",
            120000,
            PaymentStatus.SUCCESS);
    Ticket paperTicket =
        ticket(
            920L, reservation, payment, "tk_paper_gift", "nonce-paper-gift", TicketStatus.ISSUED);

    when(ticketRepository.findByTicketNumberForUpdate("tk_paper_gift"))
        .thenReturn(Optional.of(paperTicket));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                ticketService.giftTicket(
                    40L, "tk_paper_gift", new TicketGiftRequestDto("friend@example.com", "선물")));

    assertEquals(TicketErrorCode.TICKET_NOT_GIFTABLE, exception.getErrorCode());
    verify(userRepository, never()).findByEmail(any());
  }

  @Test
  void acceptGift_shouldTransferOwnerRotateQrAndNotifySender() {
    Game game = game(1L);
    Seat seat = seat(110L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            510L,
            50L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            710L, reservation, "pay_ticket_10", "idem-ticket-10", 120000, PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(909L, reservation, payment, "tk_gift_accept", "nonce-before", TicketStatus.ISSUED);
    issued.requestGift(50L, 51L, "받아줘", OffsetDateTime.now(), OffsetDateTime.now().plusHours(1));

    when(ticketRepository.findByTicketNumberForUpdate("tk_gift_accept"))
        .thenReturn(Optional.of(issued));
    when(ticketQrCodec.encode(any(TicketQrCodec.TicketQrPayload.class)))
        .thenReturn("accepted-qr-token");

    var response = ticketService.acceptGift(51L, "tk_gift_accept");

    assertEquals(51L, issued.getCurrentOwnerUserId());
    assertEquals(TicketGiftStatus.ACCEPTED, issued.getGiftStatus());
    assertNotNull(issued.getGiftedAt());
    assertEquals("ACCEPTED", response.giftStatus());
    assertEquals(true, response.gifted());
    assertEquals(true, response.giftTransferUsed());
    assertEquals(true, response.canReturnGift());
    assertEquals("accepted-qr-token", response.qrToken());
    verify(notificationRequestPort).notifyTicketGiftAccepted(issued, 50L, 51L);

    String acceptedNonce = issued.getQrNonce();
    ticketService.returnGift(51L, "tk_gift_accept");
    assertEquals(50L, issued.getCurrentOwnerUserId());
    assertEquals(TicketGiftStatus.RETURNED, issued.getGiftStatus());
    assertEquals(true, issued.hasCompletedGiftTransfer());
    org.junit.jupiter.api.Assertions.assertNotEquals(acceptedNonce, issued.getQrNonce());
  }

  @Test
  void declineGift_shouldKeepOwnerAndNotifySender() {
    Game game = game(1L);
    Seat seat = seat(111L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            511L,
            52L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            711L, reservation, "pay_ticket_11", "idem-ticket-11", 120000, PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(910L, reservation, payment, "tk_gift_decline", "nonce-decline", TicketStatus.ISSUED);
    issued.requestGift(52L, 53L, "받아줘", OffsetDateTime.now(), OffsetDateTime.now().plusHours(1));

    when(ticketRepository.findByTicketNumberForUpdate("tk_gift_decline"))
        .thenReturn(Optional.of(issued));

    var response = ticketService.declineGift(53L, "tk_gift_decline");

    assertEquals(52L, issued.getCurrentOwnerUserId());
    assertEquals(TicketGiftStatus.DECLINED, issued.getGiftStatus());
    assertEquals("DECLINED", response.giftStatus());
    assertNull(response.qrToken());
    verify(notificationRequestPort).notifyTicketGiftDeclined(issued, 52L, 53L);
  }

  @Test
  void revokeGift_shouldKeepOwnerAndNotifyRecipient() {
    Game game = game(1L);
    Seat seat = seat(112L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            512L,
            54L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            712L, reservation, "pay_ticket_12", "idem-ticket-12", 120000, PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(911L, reservation, payment, "tk_gift_revoke", "nonce-revoke", TicketStatus.ISSUED);
    issued.requestGift(54L, 55L, "받아줘", OffsetDateTime.now(), OffsetDateTime.now().plusHours(1));

    when(ticketRepository.findByTicketNumberForUpdate("tk_gift_revoke"))
        .thenReturn(Optional.of(issued));
    when(ticketQrCodec.encode(any(TicketQrCodec.TicketQrPayload.class)))
        .thenReturn("sender-qr-token");

    var response = ticketService.revokeGift(54L, "tk_gift_revoke");

    assertEquals(54L, issued.getCurrentOwnerUserId());
    assertEquals(TicketGiftStatus.REVOKED, issued.getGiftStatus());
    assertEquals("REVOKED", response.giftStatus());
    assertEquals("sender-qr-token", response.qrToken());
    verify(notificationRequestPort).notifyTicketGiftRevoked(issued, 54L, 55L);
  }

  @Test
  void expireGiftRequests_shouldExpirePendingRequestsAndNotifyUsers() {
    Game game = game(1L);
    Seat seat = seat(113L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            513L,
            56L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            713L, reservation, "pay_ticket_13", "idem-ticket-13", 120000, PaymentStatus.SUCCESS);
    Ticket issued =
        ticket(912L, reservation, payment, "tk_gift_expire", "nonce-expire", TicketStatus.ISSUED);
    issued.requestGift(
        56L, 57L, "받아줘", OffsetDateTime.now().minusHours(2), OffsetDateTime.now().minusHours(1));

    when(ticketRepository.findExpiredGiftRequestIds(any(), any(), any())).thenReturn(List.of(912L));
    when(ticketRepository.findByIdForUpdate(912L)).thenReturn(Optional.of(issued));

    int expiredCount = ticketService.expireGiftRequests();

    assertEquals(1, expiredCount);
    assertEquals(TicketGiftStatus.EXPIRED, issued.getGiftStatus());
    assertEquals(56L, issued.getCurrentOwnerUserId());
    verify(notificationRequestPort).notifyTicketGiftExpired(issued, 56L, 57L);
  }
}
