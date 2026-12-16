package com.ticketwar.ticketservice.ticket.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TicketCommandStore {
  void lockIssuanceKey(String key);

  void rememberCancellation(String key, OffsetDateTime now);

  boolean wasCancelled(String paymentRequestId, Long reservationId);

  Optional<TicketRecord> findByTicketNumber(String ticketNumber);

  Optional<TicketRecord> findByTicketNumberForUpdate(String ticketNumber);

  List<TicketRecord> findByOwnerUserId(Long userId);

  List<TicketRecord> findByReservationIds(Collection<Long> reservationIds);

  Optional<TicketRecord> findByPaymentRequestId(String paymentRequestId);

  Optional<TicketRecord> findByPaymentRequestIdForUpdate(String paymentRequestId);

  Optional<TicketRecord> findByReservationIdForUpdate(Long reservationId);

  TicketRecord insertTicket(
      TicketIssueCandidate candidate, String ticketNumber, String qrNonce, OffsetDateTime issuedAt);

  TicketRecord enrichTicketProjection(
      String paymentRequestId, TicketIssueCandidate candidate, OffsetDateTime updatedAt);

  TicketRecord transferOwnership(
      String ticketNumber, Long ownerUserId, String qrNonce, OffsetDateTime updatedAt);

  TicketRecord updateTicket(String ticketNumber, TicketUpdateCommand command);

  void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      String ticketNumber,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt);
}
