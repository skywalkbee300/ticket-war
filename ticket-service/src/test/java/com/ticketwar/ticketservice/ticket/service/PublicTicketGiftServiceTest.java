package com.ticketwar.ticketservice.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.ticketservice.ticket.domain.TicketGiftStatus;
import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketGiftRequestDto;
import com.ticketwar.ticketservice.ticket.repository.TicketCommandStore;
import com.ticketwar.ticketservice.ticket.repository.TicketGiftRecord;
import com.ticketwar.ticketservice.ticket.repository.TicketGiftStore;
import com.ticketwar.ticketservice.ticket.repository.TicketRecord;
import com.ticketwar.ticketservice.user.UserDirectoryClient;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

class PublicTicketGiftServiceTest {

  private final Clock clock = Clock.fixed(Instant.parse("2026-07-13T01:00:00Z"), ZoneOffset.UTC);
  private TicketCommandStore ticketCommandStore;
  private TicketGiftStore ticketGiftStore;
  private UserDirectoryClient userDirectoryClient;
  private PublicTicketGiftService service;

  @BeforeEach
  void setUp() {
    ticketCommandStore = mock(TicketCommandStore.class);
    ticketGiftStore = mock(TicketGiftStore.class);
    userDirectoryClient = mock(UserDirectoryClient.class);
    PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    when(transactionManager.getTransaction(any(TransactionDefinition.class)))
        .thenReturn(new SimpleTransactionStatus());
    service =
        new PublicTicketGiftService(
            ticketCommandStore,
            ticketGiftStore,
            userDirectoryClient,
            clock,
            transactionManager,
            new ObjectMapper().findAndRegisterModules());
  }

  @Test
  void requestGift_shouldResolveUserBeforeOpeningTicketTransaction() {
    TicketRecord ticket = ticket(30L, "nonce-old");
    when(userDirectoryClient.resolveActiveUserId("friend@example.com")).thenReturn(31L);
    when(ticketCommandStore.findByTicketNumberForUpdate("TW-1")).thenReturn(Optional.of(ticket));
    when(ticketGiftStore.findByTicketNumberForUpdate("TW-1")).thenReturn(Optional.empty());
    when(ticketGiftStore.requestGift(any(), any(), any(), any(), any(), any()))
        .thenReturn(pendingGift());

    service.requestGift(
        30L, "TW-1", new PublicTicketGiftRequestDto("friend@example.com", " 즐겁게 보고 와! "));

    verify(userDirectoryClient).resolveActiveUserId("friend@example.com");
    verify(ticketGiftStore)
        .requestGift(
            org.mockito.ArgumentMatchers.eq("TW-1"),
            org.mockito.ArgumentMatchers.eq(30L),
            org.mockito.ArgumentMatchers.eq(31L),
            org.mockito.ArgumentMatchers.eq("즐겁게 보고 와!"),
            any(OffsetDateTime.class),
            argThat(expiresAt -> expiresAt.equals(now().plusHours(24))));
    verify(ticketCommandStore)
        .insertDomainEvent(
            any(),
            org.mockito.ArgumentMatchers.eq("ticket.gift.requested.v1"),
            org.mockito.ArgumentMatchers.eq(1),
            org.mockito.ArgumentMatchers.eq("TW-1"),
            any(),
            any(),
            org.mockito.ArgumentMatchers.eq(now()));
  }

  @Test
  void acceptGift_shouldTransferOwnershipAndRotateQrNonce() {
    TicketRecord ticket = ticket(30L, "nonce-old");
    when(ticketCommandStore.findByTicketNumberForUpdate("TW-1")).thenReturn(Optional.of(ticket));
    when(ticketGiftStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(pendingGift()));
    when(ticketGiftStore.updateStatus("TW-1", TicketGiftStatus.ACCEPTED, now(), now()))
        .thenReturn(acceptedGift());

    service.acceptGift(31L, "TW-1");

    verify(ticketCommandStore)
        .transferOwnership(
            org.mockito.ArgumentMatchers.eq("TW-1"),
            org.mockito.ArgumentMatchers.eq(31L),
            argThat(nonce -> !"nonce-old".equals(nonce) && nonce.length() == 32),
            org.mockito.ArgumentMatchers.eq(now()));
    verify(ticketGiftStore).updateStatus("TW-1", TicketGiftStatus.ACCEPTED, now(), now());
  }

  @Test
  void acceptGift_shouldRejectNonRecipient() {
    when(ticketCommandStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(ticket(30L, "nonce-old")));
    when(ticketGiftStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(pendingGift()));

    assertThatThrownBy(() -> service.acceptGift(32L, "TW-1"))
        .isInstanceOf(ResponseStatusException.class);

    verify(ticketCommandStore, never()).transferOwnership(any(), any(), any(), any());
  }

  @Test
  void returnGift_shouldOnlyAllowRecipientAndRotateNonceWithoutResettingTransfer() {
    var accepted = acceptedGift();
    when(ticketCommandStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(ticket(31L, "recipient-nonce")));
    when(ticketGiftStore.findByTicketNumberForUpdate("TW-1")).thenReturn(Optional.of(accepted));

    assertThatThrownBy(() -> service.returnGift(30L, "TW-1"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("403");
    verify(ticketCommandStore, never()).transferOwnership(any(), any(), any(), any());

    service.returnGift(31L, "TW-1");
    verify(ticketCommandStore)
        .transferOwnership(
            org.mockito.ArgumentMatchers.eq("TW-1"),
            org.mockito.ArgumentMatchers.eq(30L),
            argThat(nonce -> !"recipient-nonce".equals(nonce) && nonce.length() == 32),
            org.mockito.ArgumentMatchers.eq(now()));
    verify(ticketGiftStore)
        .updateStatus("TW-1", TicketGiftStatus.RETURNED, now(), accepted.giftedAt());
  }

  @Test
  void returnGift_shouldRejectCheckedInTickets() {
    TicketRecord checkedIn = mock(TicketRecord.class);
    when(checkedIn.ticketNumber()).thenReturn("TW-1");
    when(checkedIn.ownerUserId()).thenReturn(31L);
    when(checkedIn.status()).thenReturn(TicketStatus.CHECKED_IN);
    when(ticketCommandStore.findByTicketNumberForUpdate("TW-1")).thenReturn(Optional.of(checkedIn));
    when(ticketGiftStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(acceptedGift()));

    assertThatThrownBy(() -> service.returnGift(31L, "TW-1"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("409");
    verify(ticketCommandStore, never()).transferOwnership(any(), any(), any(), any());
  }

  @Test
  void requestGift_shouldRejectBothReceivedAndReturnedTickets() {
    var returned =
        new TicketGiftRecord(
            "TW-1",
            30L,
            31L,
            TicketGiftStatus.RETURNED,
            now().minusMinutes(1),
            now(),
            null,
            now().minusSeconds(5),
            null);
    when(userDirectoryClient.resolveActiveUserId("other@example.com")).thenReturn(32L);
    when(ticketCommandStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(ticket(31L, "received")), Optional.of(ticket(30L, "returned")));
    when(ticketGiftStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(acceptedGift()), Optional.of(returned));
    var request = new PublicTicketGiftRequestDto("other@example.com", null);
    assertThatThrownBy(() -> service.requestGift(31L, "TW-1", request))
        .hasMessageContaining("already been transferred");
    assertThatThrownBy(() -> service.requestGift(30L, "TW-1", request))
        .hasMessageContaining("already been transferred");
    verify(ticketGiftStore, never()).requestGift(any(), any(), any(), any(), any(), any());
  }

  @Test
  void expireGiftRequests_shouldExpirePendingGiftAndPublishEvent() {
    TicketGiftRecord expiredGift = expiredGift();
    when(ticketGiftStore.findExpiredTicketNumbers(now(), 200)).thenReturn(List.of("TW-1"));
    when(ticketCommandStore.findByTicketNumberForUpdate("TW-1"))
        .thenReturn(Optional.of(ticket(30L, "nonce-old")));
    when(ticketGiftStore.findByTicketNumberForUpdate("TW-1")).thenReturn(Optional.of(expiredGift));
    when(ticketGiftStore.updateStatus("TW-1", TicketGiftStatus.EXPIRED, now(), null))
        .thenReturn(expiredGift);

    int expiredCount = service.expireGiftRequests();

    assertThat(expiredCount).isEqualTo(1);
    verify(ticketGiftStore).updateStatus("TW-1", TicketGiftStatus.EXPIRED, now(), null);
    verify(ticketCommandStore)
        .insertDomainEvent(
            any(),
            org.mockito.ArgumentMatchers.eq("ticket.gift.expired.v1"),
            org.mockito.ArgumentMatchers.eq(1),
            org.mockito.ArgumentMatchers.eq("TW-1"),
            any(),
            any(),
            org.mockito.ArgumentMatchers.eq(now()));
  }

  private TicketGiftRecord pendingGift() {
    return new TicketGiftRecord(
        "TW-1",
        30L,
        31L,
        TicketGiftStatus.PENDING,
        now().minusMinutes(1),
        null,
        now().plusHours(24),
        null,
        "message");
  }

  private TicketGiftRecord acceptedGift() {
    return new TicketGiftRecord(
        "TW-1",
        30L,
        31L,
        TicketGiftStatus.ACCEPTED,
        now().minusMinutes(1),
        now(),
        null,
        now(),
        "message");
  }

  private TicketGiftRecord expiredGift() {
    return new TicketGiftRecord(
        "TW-1",
        30L,
        31L,
        TicketGiftStatus.PENDING,
        now().minusHours(25),
        null,
        now().minusHours(1),
        null,
        "message");
  }

  private TicketRecord ticket(Long ownerUserId, String qrNonce) {
    return new TicketRecord(
        1L,
        10L,
        20L,
        "pay_1",
        "TW-1",
        qrNonce,
        TicketStatus.ISSUED,
        30L,
        ownerUserId,
        40L,
        50L,
        "MOBILE_QR",
        "ONLINE",
        "GENERAL",
        now(),
        null,
        null,
        null,
        null);
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
