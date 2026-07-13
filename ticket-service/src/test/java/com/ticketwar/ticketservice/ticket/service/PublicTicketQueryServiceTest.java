package com.ticketwar.ticketservice.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.ticketservice.ticket.domain.TicketGiftStatus;
import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketProjectionListResponseDto;
import com.ticketwar.ticketservice.ticket.repository.TicketCommandStore;
import com.ticketwar.ticketservice.ticket.repository.TicketGiftRecord;
import com.ticketwar.ticketservice.ticket.repository.TicketGiftStore;
import com.ticketwar.ticketservice.ticket.repository.TicketRecord;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PublicTicketQueryServiceTest {

  private TicketCommandStore ticketCommandStore;
  private TicketGiftStore ticketGiftStore;
  private TicketQrEncoder ticketQrEncoder;
  private PublicTicketQueryService service;

  @BeforeEach
  void setUp() {
    ticketCommandStore = mock(TicketCommandStore.class);
    ticketGiftStore = mock(TicketGiftStore.class);
    ticketQrEncoder = mock(TicketQrEncoder.class);
    service =
        new PublicTicketQueryService(
            ticketCommandStore,
            ticketGiftStore,
            ticketQrEncoder,
            Clock.fixed(Instant.parse("2026-07-13T01:00:00Z"), ZoneOffset.UTC));
    when(ticketGiftStore.findByTicketNumbers(org.mockito.ArgumentMatchers.any()))
        .thenReturn(java.util.Map.of());
  }

  @Test
  void getMyTickets_shouldReturnOwnerTicketsWithQrToken() {
    TicketRecord ticket = ticket(30L, TicketStatus.ISSUED, "MOBILE_QR");
    when(ticketCommandStore.findByOwnerUserId(30L)).thenReturn(List.of(ticket));
    when(ticketQrEncoder.encode("TW-1", "nonce")).thenReturn("signed-qr");

    PublicTicketListResponseDto response = service.getMyTickets(30L);

    assertThat(response.tickets())
        .singleElement()
        .satisfies(
            value -> {
              assertThat(value.ticketNumber()).isEqualTo("TW-1");
              assertThat(value.stadiumName()).isEqualTo("가상 야구장");
              assertThat(value.qrToken()).isEqualTo("signed-qr");
              assertThat(value.paymentDisplayText()).contains("24,000원");
            });
    verify(ticketQrEncoder).encode("TW-1", "nonce");
  }

  @Test
  void getMyTicket_shouldHideQrForPaperOrUnavailableTicket() {
    TicketRecord ticket = ticket(30L, TicketStatus.CHECKED_IN, "PAPER_PICKUP");
    when(ticketCommandStore.findByTicketNumber("TW-1")).thenReturn(Optional.of(ticket));

    PublicTicketResponseDto response = service.getMyTicket(30L, "TW-1");

    assertThat(response.qrToken()).isNull();
    assertThat(response.deliveryMethodLabel()).isEqualTo("현장 종이 수령");
  }

  @Test
  void getMyTicket_shouldNotRevealOtherUsersTicket() {
    when(ticketCommandStore.findByTicketNumber("TW-1"))
        .thenReturn(Optional.of(ticket(31L, TicketStatus.ISSUED, "MOBILE_QR")));

    assertThatThrownBy(() -> service.getMyTicket(30L, "TW-1"))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(404));
  }

  @Test
  void getMyTicket_shouldExposePendingGiftToRecipientWithoutQr() {
    TicketRecord ticket = ticket(30L, TicketStatus.ISSUED, "MOBILE_QR");
    OffsetDateTime now = OffsetDateTime.parse("2026-07-13T10:00:00+09:00");
    TicketGiftRecord gift =
        new TicketGiftRecord(
            "TW-1",
            30L,
            31L,
            TicketGiftStatus.PENDING,
            now.minusMinutes(1),
            null,
            now.plusHours(24),
            null,
            "즐겁게 보고 와!");
    when(ticketCommandStore.findByTicketNumber("TW-1")).thenReturn(Optional.of(ticket));
    when(ticketGiftStore.findByTicketNumber("TW-1")).thenReturn(Optional.of(gift));

    PublicTicketResponseDto response = service.getMyTicket(31L, "TW-1");

    assertThat(response.giftStatus()).isEqualTo("PENDING");
    assertThat(response.canAcceptGift()).isTrue();
    assertThat(response.canDeclineGift()).isTrue();
    assertThat(response.qrToken()).isNull();
  }

  @Test
  void getMyTickets_shouldHideExpiredPendingGiftFromRecipient() {
    TicketRecord ticket = ticket(30L, TicketStatus.ISSUED, "MOBILE_QR");
    OffsetDateTime now = OffsetDateTime.parse("2026-07-13T10:00:00+09:00");
    TicketGiftRecord gift =
        new TicketGiftRecord(
            "TW-1",
            30L,
            31L,
            TicketGiftStatus.PENDING,
            now.minusHours(25),
            null,
            now.minusHours(1),
            null,
            "만료된 선물");
    when(ticketCommandStore.findByOwnerUserId(31L)).thenReturn(List.of(ticket));
    when(ticketGiftStore.findByTicketNumbers(List.of("TW-1"))).thenReturn(Map.of("TW-1", gift));

    PublicTicketListResponseDto response = service.getMyTickets(31L);

    assertThat(response.tickets()).isEmpty();
  }

  @Test
  void getOwnedTickets_shouldExcludePendingGiftRecipientUntilAccepted() {
    TicketRecord ticket = ticket(30L, TicketStatus.ISSUED, "MOBILE_QR");
    when(ticketCommandStore.findByOwnerUserId(31L)).thenReturn(List.of(ticket));

    PublicTicketListResponseDto response = service.getOwnedTickets(31L);

    assertThat(response.tickets()).isEmpty();
  }

  @Test
  void getTicketProjectionsByReservationIds_shouldReturnNeutralHistoryFields() {
    TicketRecord ticket = ticket(30L, TicketStatus.CANCELLED, "MOBILE_QR");
    when(ticketCommandStore.findByReservationIds(List.of(10L))).thenReturn(List.of(ticket));

    TicketProjectionListResponseDto response =
        service.getTicketProjectionsByReservationIds(java.util.Arrays.asList(10L, 10L, null));

    assertThat(response.tickets())
        .singleElement()
        .satisfies(
            projection -> {
              assertThat(projection.reservationId()).isEqualTo(10L);
              assertThat(projection.ticketNumber()).isEqualTo("TW-1");
              assertThat(projection.status()).isEqualTo("CANCELLED");
              assertThat(projection.cancelledAt()).isNotNull();
            });
    verify(ticketCommandStore).findByReservationIds(List.of(10L));
  }

  private TicketRecord ticket(Long ownerUserId, TicketStatus status, String deliveryMethod) {
    OffsetDateTime now = OffsetDateTime.parse("2026-07-13T10:00:00+09:00");
    return new TicketRecord(
        1L,
        10L,
        20L,
        "pay_1",
        "TW-1",
        "nonce",
        status,
        30L,
        ownerUserId,
        40L,
        50L,
        deliveryMethod,
        "ONLINE",
        "GENERAL",
        "가상 야구장",
        "홈팀",
        "원정팀",
        now.plusDays(1),
        "SCHEDULED",
        null,
        "1루 스카이존",
        "A",
        12,
        "ADULT",
        24000,
        24000,
        0,
        null,
        0,
        24000,
        now,
        status == TicketStatus.CHECKED_IN ? now.plusHours(1) : null,
        status == TicketStatus.CHECKED_IN ? "GATE-A" : null,
        status == TicketStatus.CHECKED_IN ? 99L : null,
        status == TicketStatus.CANCELLED ? now.plusHours(1) : null);
  }
}
