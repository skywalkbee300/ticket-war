package com.ticketwar.ticketservice.ticket.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface TicketCommandStore {

  Optional<TicketRecord> findByTicketNumber(String ticketNumber);

  Optional<TicketRecord> findByTicketNumberForUpdate(String ticketNumber);

  Optional<TicketRecord> findByPaymentRequestId(String paymentRequestId);

  Optional<TicketRecord> findByPaymentRequestIdForUpdate(String paymentRequestId);

  Optional<TicketIssueCandidate> findIssueCandidate(String paymentRequestId, Long reservationId);

  TicketRecord insertTicket(
      TicketIssueCandidate candidate, String ticketNumber, String qrNonce, OffsetDateTime issuedAt);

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
