package com.ticketwar.ticketservice.ticket.service;

import com.ticketwar.ticketservice.ticket.domain.TicketGiftStatus;
import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketProjectionListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketProjectionResponseDto;
import com.ticketwar.ticketservice.ticket.repository.TicketCommandStore;
import com.ticketwar.ticketservice.ticket.repository.TicketGiftRecord;
import com.ticketwar.ticketservice.ticket.repository.TicketGiftStore;
import com.ticketwar.ticketservice.ticket.repository.TicketRecord;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PublicTicketQueryService {

  private final TicketCommandStore ticketCommandStore;
  private final TicketGiftStore ticketGiftStore;
  private final TicketQrEncoder ticketQrEncoder;
  private final Clock clock;

  public PublicTicketQueryService(
      TicketCommandStore ticketCommandStore,
      TicketGiftStore ticketGiftStore,
      TicketQrEncoder ticketQrEncoder,
      Clock clock) {
    this.ticketCommandStore = ticketCommandStore;
    this.ticketGiftStore = ticketGiftStore;
    this.ticketQrEncoder = ticketQrEncoder;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public PublicTicketListResponseDto getMyTickets(Long userId) {
    requireUser(userId);
    List<TicketRecord> tickets = ticketCommandStore.findByOwnerUserId(userId);
    Map<String, TicketGiftRecord> gifts =
        ticketGiftStore.findByTicketNumbers(
            tickets.stream().map(TicketRecord::ticketNumber).toList());
    return new PublicTicketListResponseDto(
        tickets.stream()
            .filter(ticket -> canView(ticket, gifts.get(ticket.ticketNumber()), userId))
            .map(ticket -> toResponse(ticket, gifts.get(ticket.ticketNumber()), userId))
            .toList());
  }

  @Transactional(readOnly = true)
  public PublicTicketListResponseDto getOwnedTickets(Long userId) {
    requireUser(userId);
    List<TicketRecord> tickets =
        ticketCommandStore.findByOwnerUserId(userId).stream()
            .filter(ticket -> userId.equals(ownerId(ticket)))
            .toList();
    Map<String, TicketGiftRecord> gifts =
        ticketGiftStore.findByTicketNumbers(
            tickets.stream().map(TicketRecord::ticketNumber).toList());
    return new PublicTicketListResponseDto(
        tickets.stream()
            .map(ticket -> toResponse(ticket, gifts.get(ticket.ticketNumber()), userId))
            .toList());
  }

  @Transactional(readOnly = true)
  public TicketProjectionListResponseDto getTicketProjectionsByReservationIds(
      List<Long> reservationIds) {
    if (reservationIds == null || reservationIds.isEmpty()) {
      return new TicketProjectionListResponseDto(List.of());
    }
    List<Long> normalizedIds =
        reservationIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
    if (normalizedIds.isEmpty()) {
      return new TicketProjectionListResponseDto(List.of());
    }
    return new TicketProjectionListResponseDto(
        ticketCommandStore.findByReservationIds(normalizedIds).stream()
            .map(this::toProjectionResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public PublicTicketResponseDto getMyTicket(Long userId, String ticketNumber) {
    requireUser(userId);
    if (ticketNumber == null || ticketNumber.isBlank()) {
      throw notFound();
    }
    TicketRecord ticket =
        ticketCommandStore.findByTicketNumber(ticketNumber.trim()).orElseThrow(this::notFound);
    TicketGiftRecord gift = ticketGiftStore.findByTicketNumber(ticket.ticketNumber()).orElse(null);
    if (!canView(ticket, gift, userId)) {
      throw notFound();
    }
    return toResponse(ticket, gift, userId);
  }

  @Transactional(readOnly = true)
  public PublicTicketResponseDto getTicketForGiftParticipant(Long userId, String ticketNumber) {
    requireUser(userId);
    TicketRecord ticket =
        ticketCommandStore.findByTicketNumber(ticketNumber).orElseThrow(this::notFound);
    TicketGiftRecord gift = ticketGiftStore.findByTicketNumber(ticketNumber).orElse(null);
    if (!userId.equals(ownerId(ticket)) && !isGiftParticipant(gift, userId)) {
      throw notFound();
    }
    return toResponse(ticket, gift, userId);
  }

  private PublicTicketResponseDto toResponse(
      TicketRecord ticket, TicketGiftRecord gift, Long viewerUserId) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    String deliveryMethod = defaultText(ticket.deliveryMethod(), "MOBILE_QR");
    String bookingChannel = defaultText(ticket.bookingChannel(), "ONLINE");
    TicketGiftStatus giftStatus = effectiveGiftStatus(gift, now);
    boolean pending = gift != null && giftStatus == TicketGiftStatus.PENDING;
    boolean recipientViewer = pending && viewerUserId.equals(gift.toUserId());
    boolean senderViewer = pending && viewerUserId.equals(gift.fromUserId());
    String qrToken =
        ticket.status() == TicketStatus.ISSUED
                && "MOBILE_QR".equals(deliveryMethod)
                && viewerUserId.equals(ownerId(ticket))
            ? ticketQrEncoder.encode(ticket.ticketNumber(), ticket.qrNonce())
            : null;
    return new PublicTicketResponseDto(
        ticket.ticketNumber(),
        ticket.paymentRequestId(),
        ticket.gameId(),
        ticket.stadiumName(),
        ticket.homeTeam(),
        ticket.awayTeam(),
        ticket.startsAt(),
        defaultText(ticket.gameStatus(), "SCHEDULED"),
        ticket.gameStatusReason(),
        ticket.seatId(),
        ticket.section(),
        ticket.rowLabel(),
        ticket.seatNumber(),
        bookingChannel,
        bookingChannelLabel(bookingChannel),
        bookingChannelGuide(bookingChannel),
        paymentDisplayText(bookingChannel, ticket.paymentAmount()),
        defaultText(ticket.ticketType(), "ADULT"),
        ticket.priceSnapshot(),
        ticket.basePriceSnapshot(),
        ticket.discountAmountSnapshot(),
        ticket.promotionCode(),
        ticket.promotionDiscountAmount(),
        deliveryMethod,
        deliveryMethodLabel(deliveryMethod),
        deliveryMethodGuide(deliveryMethod),
        ticket.status().name(),
        ticket.issuedAt(),
        ticket.checkedInAt(),
        giftStatus == TicketGiftStatus.ACCEPTED,
        gift == null ? null : gift.fromUserId(),
        gift == null ? null : gift.toUserId(),
        giftStatus == null ? "NONE" : giftStatus.name(),
        gift == null ? null : gift.requestedAt(),
        gift == null ? null : gift.respondedAt(),
        gift == null ? null : gift.expiresAt(),
        gift == null ? null : gift.giftedAt(),
        gift == null ? null : gift.message(),
        recipientViewer,
        recipientViewer,
        senderViewer,
        !ownerId(ticket).equals(ticket.userId()) || (gift != null && gift.hasCompletedTransfer()),
        giftStatus == TicketGiftStatus.ACCEPTED
            && qrToken != null
            && viewerUserId.equals(gift.toUserId())
            && !"CANCELED".equals(ticket.gameStatus()),
        qrToken);
  }

  private TicketProjectionResponseDto toProjectionResponse(TicketRecord ticket) {
    return new TicketProjectionResponseDto(
        ticket.reservationId(),
        ticket.ticketNumber(),
        ticket.status().name(),
        ticket.issuedAt(),
        ticket.checkedInAt(),
        ticket.cancelledAt());
  }

  private boolean canView(TicketRecord ticket, TicketGiftRecord gift, Long userId) {
    return userId.equals(ownerId(ticket))
        || (gift != null
            && gift.isPendingAt(OffsetDateTime.now(clock))
            && userId.equals(gift.toUserId()));
  }

  private boolean isGiftParticipant(TicketGiftRecord gift, Long userId) {
    return gift != null && (userId.equals(gift.fromUserId()) || userId.equals(gift.toUserId()));
  }

  private TicketGiftStatus effectiveGiftStatus(TicketGiftRecord gift, OffsetDateTime now) {
    return gift != null && gift.isExpiredAt(now)
        ? TicketGiftStatus.EXPIRED
        : gift == null ? null : gift.status();
  }

  private Long ownerId(TicketRecord ticket) {
    return ticket.ownerUserId() == null ? ticket.userId() : ticket.ownerUserId();
  }

  private void requireUser(Long userId) {
    if (userId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
    }
  }

  private ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found.");
  }

  private String defaultText(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  private String bookingChannelLabel(String channel) {
    return switch (channel) {
      case "BOX_OFFICE" -> "현장 발권";
      case "SEASON_TICKET" -> "시즌권";
      case "INVITATION" -> "초청 티켓";
      case "ADMIN_HOLD" -> "운영 보류";
      case "GROUP_BOOKING" -> "단체 예매";
      case "RESALE" -> "취소표 예매";
      default -> "일반 예매";
    };
  }

  private String bookingChannelGuide(String channel) {
    return switch (channel) {
      case "BOX_OFFICE" -> "현장에서 발권된 티켓입니다.";
      case "SEASON_TICKET" -> "시즌권 혜택으로 발급된 티켓입니다.";
      case "INVITATION" -> "구단 초청으로 발급된 티켓입니다.";
      case "ADMIN_HOLD" -> "운영 목적으로 임시 확보된 좌석입니다.";
      case "GROUP_BOOKING" -> "단체 예매로 발급된 티켓입니다.";
      case "RESALE" -> "취소표 예매로 발급된 티켓입니다.";
      default -> "온라인 예매로 발급된 티켓입니다.";
    };
  }

  private String paymentDisplayText(String channel, Integer amount) {
    return switch (channel) {
      case "SEASON_TICKET" -> "시즌권 발급";
      case "INVITATION" -> "초청 발급";
      case "BOX_OFFICE" -> "현장 결제 완료";
      case "GROUP_BOOKING" -> "단체 예매 처리 완료";
      case "ADMIN_HOLD" -> "결제 없음";
      default -> amount == null ? "결제 정보 없음" : "결제 완료 " + String.format("%,d원", amount);
    };
  }

  private String deliveryMethodLabel(String method) {
    return switch (method) {
      case "PAPER_PICKUP" -> "현장 종이 수령";
      case "BOX_OFFICE_PAPER" -> "현장 판매 종이 티켓";
      default -> "모바일 QR";
    };
  }

  private String deliveryMethodGuide(String method) {
    return switch (method) {
      case "PAPER_PICKUP" -> "온라인 예매 후 현장에서 종이 티켓을 수령하는 방식입니다.";
      case "BOX_OFFICE_PAPER" -> "매표소 현장 판매로 발급된 종이 티켓입니다.";
      default -> "모바일 QR로만 입장할 수 있습니다. 현장 종이 티켓 출력은 지원하지 않습니다.";
    };
  }
}
