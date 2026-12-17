package com.ticketwar.ticketservice.ticket.service;

import com.fasterxml.jackson.core.JsonProcessingException;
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
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PublicTicketGiftService {

  private static final long GIFT_TTL_HOURS = 24;
  private static final int EXPIRE_BATCH_SIZE = 200;

  private final TicketCommandStore ticketCommandStore;
  private final TicketGiftStore ticketGiftStore;
  private final UserDirectoryClient userDirectoryClient;
  private final Clock clock;
  private final TransactionTemplate transactionTemplate;
  private final ObjectMapper objectMapper;

  public PublicTicketGiftService(
      TicketCommandStore ticketCommandStore,
      TicketGiftStore ticketGiftStore,
      UserDirectoryClient userDirectoryClient,
      Clock clock,
      PlatformTransactionManager transactionManager,
      ObjectMapper objectMapper) {
    this.ticketCommandStore = ticketCommandStore;
    this.ticketGiftStore = ticketGiftStore;
    this.userDirectoryClient = userDirectoryClient;
    this.clock = clock;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.objectMapper = objectMapper;
  }

  public void requestGift(
      Long senderUserId, String ticketNumber, PublicTicketGiftRequestDto request) {
    requireUser(senderUserId);
    if (request == null || request.recipientEmail() == null) {
      throw badRequest("Recipient email is required.");
    }
    Long recipientUserId = resolveRecipient(request.recipientEmail().trim());
    transactionTemplate.executeWithoutResult(
        status ->
            requestGiftInTransaction(
                senderUserId, recipientUserId, ticketNumber, normalizeMessage(request.message())));
  }

  private void requestGiftInTransaction(
      Long senderUserId, Long recipientUserId, String ticketNumber, String message) {
    if (senderUserId.equals(recipientUserId)) {
      throw badRequest("A ticket cannot be gifted to the current owner.");
    }
    TicketRecord ticket = findTicketForUpdate(ticketNumber);
    OffsetDateTime now = now();
    TicketGiftRecord existing =
        ticketGiftStore.findByTicketNumberForUpdate(ticketNumber).orElse(null);
    expireIfNeeded(existing, now);
    requireGiftableOwner(ticket, senderUserId);
    requireUnusedTransfer(ticket, existing);
    if (existing != null && existing.isPendingAt(now)) {
      throw conflict("A ticket gift request is already pending.");
    }
    TicketGiftRecord gift =
        ticketGiftStore.requestGift(
            ticketNumber,
            senderUserId,
            recipientUserId,
            message,
            now,
            now.plusHours(GIFT_TTL_HOURS));
    publishGiftEvent("ticket.gift.requested.v1", gift, recipientUserId, now);
  }

  @Transactional
  public void acceptGift(Long recipientUserId, String ticketNumber) {
    requireUser(recipientUserId);
    TicketRecord ticket = findTicketForUpdate(ticketNumber);
    OffsetDateTime now = now();
    TicketGiftRecord gift = requirePendingGift(ticketNumber, now);
    if (!recipientUserId.equals(gift.toUserId())) {
      throw forbidden("Only the gift recipient can accept this ticket.");
    }
    requireGiftableOwner(ticket, gift.fromUserId());
    requireUnusedTransfer(ticket, gift);
    ticketCommandStore.transferOwnership(ticketNumber, recipientUserId, generateQrNonce(), now);
    TicketGiftRecord updated =
        ticketGiftStore.updateStatus(ticketNumber, TicketGiftStatus.ACCEPTED, now, now);
    publishGiftEvent("ticket.gift.accepted.v1", updated, updated.fromUserId(), now);
  }

  @Transactional
  public void returnGift(Long userId, String ticketNumber) {
    requireUser(userId);
    TicketRecord ticket = findTicketForUpdate(ticketNumber);
    TicketGiftRecord gift =
        ticketGiftStore
            .findByTicketNumberForUpdate(ticket.ticketNumber())
            .orElseThrow(this::conflictNoGift);
    if (gift.status() != TicketGiftStatus.ACCEPTED) {
      throw conflict("Only an accepted gift can be returned.");
    }
    if (!userId.equals(gift.toUserId())) {
      throw forbidden("Only the gift recipient can return this ticket.");
    }
    requireGiftableOwner(ticket, userId);
    OffsetDateTime now = now();
    ticketCommandStore.transferOwnership(
        ticket.ticketNumber(), gift.fromUserId(), generateQrNonce(), now);
    ticketGiftStore.updateStatus(
        ticket.ticketNumber(), TicketGiftStatus.RETURNED, now, gift.giftedAt());
  }

  @Transactional
  public void declineGift(Long recipientUserId, String ticketNumber) {
    requireUser(recipientUserId);
    findTicketForUpdate(ticketNumber);
    OffsetDateTime now = now();
    TicketGiftRecord gift = requirePendingGift(ticketNumber, now);
    if (!recipientUserId.equals(gift.toUserId())) {
      throw forbidden("Only the gift recipient can decline this ticket.");
    }
    TicketGiftRecord updated =
        ticketGiftStore.updateStatus(ticketNumber, TicketGiftStatus.DECLINED, now, null);
    publishGiftEvent("ticket.gift.declined.v1", updated, updated.fromUserId(), now);
  }

  @Transactional
  public void revokeGift(Long senderUserId, String ticketNumber) {
    requireUser(senderUserId);
    findTicketForUpdate(ticketNumber);
    OffsetDateTime now = now();
    TicketGiftRecord gift = requirePendingGift(ticketNumber, now);
    if (!senderUserId.equals(gift.fromUserId())) {
      throw forbidden("Only the gift sender can revoke this request.");
    }
    TicketGiftRecord updated =
        ticketGiftStore.updateStatus(ticketNumber, TicketGiftStatus.REVOKED, now, null);
    publishGiftEvent("ticket.gift.revoked.v1", updated, updated.toUserId(), now);
  }

  @Transactional
  public int expireGiftRequests() {
    OffsetDateTime now = now();
    int expiredCount = 0;
    for (String ticketNumber : ticketGiftStore.findExpiredTicketNumbers(now, EXPIRE_BATCH_SIZE)) {
      findTicketForUpdate(ticketNumber);
      TicketGiftRecord gift =
          ticketGiftStore.findByTicketNumberForUpdate(ticketNumber).orElse(null);
      if (gift != null && expireIfNeeded(gift, now)) {
        expiredCount++;
      }
    }
    return expiredCount;
  }

  private TicketRecord findTicketForUpdate(String ticketNumber) {
    if (ticketNumber == null || ticketNumber.isBlank()) {
      throw notFound();
    }
    return ticketCommandStore
        .findByTicketNumberForUpdate(ticketNumber.trim())
        .orElseThrow(this::notFound);
  }

  private TicketGiftRecord requirePendingGift(String ticketNumber, OffsetDateTime now) {
    TicketGiftRecord gift =
        ticketGiftStore.findByTicketNumberForUpdate(ticketNumber).orElseThrow(this::conflictNoGift);
    if (gift.isExpiredAt(now)) {
      throw conflict("The ticket gift request has expired.");
    }
    if (!gift.isPendingAt(now)) {
      throw conflict("There is no pending ticket gift request.");
    }
    return gift;
  }

  private boolean expireIfNeeded(TicketGiftRecord gift, OffsetDateTime now) {
    if (gift == null || !gift.isExpiredAt(now)) {
      return false;
    }
    TicketGiftRecord updated =
        ticketGiftStore.updateStatus(gift.ticketNumber(), TicketGiftStatus.EXPIRED, now, null);
    publishGiftEvent("ticket.gift.expired.v1", updated, updated.fromUserId(), now);
    return true;
  }

  private void requireGiftableOwner(TicketRecord ticket, Long senderUserId) {
    if (!senderUserId.equals(ownerId(ticket))) {
      throw forbidden("Only the current ticket owner can gift this ticket.");
    }
    if (ticket.status() != TicketStatus.ISSUED
        || "CANCELED".equals(ticket.gameStatus())
        || !"MOBILE_QR".equals(defaultText(ticket.deliveryMethod(), "MOBILE_QR"))) {
      throw conflict("This ticket cannot be gifted in its current state.");
    }
  }

  private void requireUnusedTransfer(TicketRecord ticket, TicketGiftRecord gift) {
    if (!ownerId(ticket).equals(ticket.userId()) || (gift != null && gift.hasCompletedTransfer())) {
      throw conflict("This ticket has already been transferred.");
    }
  }

  private Long resolveRecipient(String email) {
    try {
      return userDirectoryClient.resolveActiveUserId(email);
    } catch (HttpClientErrorException.NotFound exception) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Gift recipient was not found.");
    } catch (RestClientException exception) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "User directory is temporarily unavailable.");
    }
  }

  private Long ownerId(TicketRecord ticket) {
    return ticket.ownerUserId() == null ? ticket.userId() : ticket.ownerUserId();
  }

  private String defaultText(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  private String normalizeMessage(String message) {
    return message == null || message.isBlank() ? null : message.trim();
  }

  private String generateQrNonce() {
    return UUID.randomUUID().toString().replace("-", "");
  }

  private void publishGiftEvent(
      String eventType, TicketGiftRecord gift, Long targetUserId, OffsetDateTime occurredAt) {
    String eventId = "tkt_gift_evt_" + UUID.randomUUID().toString().replace("-", "");
    String dedupeKey =
        "ticket:"
            + gift.ticketNumber()
            + ":"
            + eventType
            + ":"
            + targetUserId
            + ":"
            + occurredAt.toInstant().toEpochMilli();
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("eventId", eventId);
    payload.put("eventType", eventType);
    payload.put("eventVersion", 1);
    payload.put("occurredAt", occurredAt);
    payload.put("ticketNumber", gift.ticketNumber());
    payload.put("userId", targetUserId);
    payload.put("senderUserId", gift.fromUserId());
    payload.put("recipientUserId", gift.toUserId());
    payload.put("giftStatus", gift.status().name());
    payload.put("giftMessage", gift.message());
    payload.put("dedupeKey", dedupeKey);
    payload.put("traceId", MDC.get("traceId"));
    ticketCommandStore.insertDomainEvent(
        eventId, eventType, 1, gift.ticketNumber(), dedupeKey, toJson(payload), occurredAt);
  }

  private String toJson(Map<String, Object> payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Ticket gift event cannot be serialized.", exception);
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }

  private void requireUser(Long userId) {
    if (userId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
    }
  }

  private ResponseStatusException badRequest(String reason) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
  }

  private ResponseStatusException forbidden(String reason) {
    return new ResponseStatusException(HttpStatus.FORBIDDEN, reason);
  }

  private ResponseStatusException conflict(String reason) {
    return new ResponseStatusException(HttpStatus.CONFLICT, reason);
  }

  private ResponseStatusException conflictNoGift() {
    return conflict("There is no pending ticket gift request.");
  }

  private ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found.");
  }
}
