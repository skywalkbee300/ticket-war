package com.ticketwar.ticketservice.ticket.repository;

import com.ticketwar.ticketservice.ticket.domain.TicketGiftStatus;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TicketGiftStore {

  Optional<TicketGiftRecord> findByTicketNumber(String ticketNumber);

  Optional<TicketGiftRecord> findByTicketNumberForUpdate(String ticketNumber);

  Map<String, TicketGiftRecord> findByTicketNumbers(Collection<String> ticketNumbers);

  List<String> findExpiredTicketNumbers(OffsetDateTime now, int limit);

  TicketGiftRecord requestGift(
      String ticketNumber,
      Long fromUserId,
      Long toUserId,
      String message,
      OffsetDateTime requestedAt,
      OffsetDateTime expiresAt);

  TicketGiftRecord updateStatus(
      String ticketNumber,
      TicketGiftStatus status,
      OffsetDateTime respondedAt,
      OffsetDateTime giftedAt);
}
