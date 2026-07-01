package com.ticketwar.backend.membership.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SeasonPassPortalServiceTest {

  @Mock private TicketRepository ticketRepository;

  @InjectMocks private SeasonPassPortalService service;

  @Test
  void getMySeasonPassPortal_shouldReturnSeasonTicketSummary() {
    Game game = game(1L);
    Reservation reservation =
        reservation(
            1L, 10L, game, seat(1L, game, SeatStatus.BOOKED), ReservationStatus.CONFIRMED, null);
    ReflectionTestUtils.setField(reservation, "bookingChannel", BookingChannel.SEASON_TICKET);
    Ticket ticket =
        new Ticket(
            reservation,
            payment(1L, reservation, "pay_1", "idem_1", 0, PaymentStatus.SUCCESS),
            "tk_1",
            "nonce_1");
    when(ticketRepository.findSeasonPassTicketsByUserId(10L)).thenReturn(List.of(ticket));

    var response = service.getMySeasonPassPortal(10L);

    assertThat(response.totalTicketCount()).isEqualTo(1);
    assertThat(response.unusedTicketCount()).isEqualTo(1);
    assertThat(response.tickets().getFirst().transferable()).isTrue();
  }

  @Test
  void getMySeasonPassPortal_shouldThrowWhenUserMissing() {
    assertThrows(BusinessException.class, () -> service.getMySeasonPassPortal(null));
  }
}
