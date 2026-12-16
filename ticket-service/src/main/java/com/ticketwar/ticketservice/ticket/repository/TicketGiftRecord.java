package com.ticketwar.ticketservice.ticket.repository;

import com.ticketwar.ticketservice.ticket.domain.TicketGiftStatus;
import java.time.OffsetDateTime;

public record TicketGiftRecord(
    String ticketNumber,
    Long fromUserId,
    Long toUserId,
    TicketGiftStatus status,
    OffsetDateTime requestedAt,
    OffsetDateTime respondedAt,
    OffsetDateTime expiresAt,
    OffsetDateTime giftedAt,
    String message) {

  public boolean hasCompletedTransfer() {
    return giftedAt != null
        || status == TicketGiftStatus.ACCEPTED
        || status == TicketGiftStatus.RETURNED;
  }

  public boolean isPendingAt(OffsetDateTime now) {
    return status == TicketGiftStatus.PENDING && (expiresAt == null || expiresAt.isAfter(now));
  }

  public boolean isExpiredAt(OffsetDateTime now) {
    return status == TicketGiftStatus.PENDING && expiresAt != null && !expiresAt.isAfter(now);
  }
}
