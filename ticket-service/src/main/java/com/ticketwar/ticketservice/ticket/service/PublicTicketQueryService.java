package com.ticketwar.ticketservice.ticket.service;

import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketResponseDto;
import com.ticketwar.ticketservice.ticket.repository.TicketCommandStore;
import com.ticketwar.ticketservice.ticket.repository.TicketRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PublicTicketQueryService {

  private final TicketCommandStore ticketCommandStore;
  private final TicketQrEncoder ticketQrEncoder;

  public PublicTicketQueryService(
      TicketCommandStore ticketCommandStore, TicketQrEncoder ticketQrEncoder) {
    this.ticketCommandStore = ticketCommandStore;
    this.ticketQrEncoder = ticketQrEncoder;
  }

  @Transactional(readOnly = true)
  public PublicTicketListResponseDto getMyTickets(Long userId) {
    requireUser(userId);
    return new PublicTicketListResponseDto(
        ticketCommandStore.findByOwnerUserId(userId).stream()
            .map(ticket -> toResponse(ticket, userId))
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
    if (!userId.equals(ownerId(ticket))) {
      throw notFound();
    }
    return toResponse(ticket, userId);
  }

  private PublicTicketResponseDto toResponse(TicketRecord ticket, Long viewerUserId) {
    String deliveryMethod = defaultText(ticket.deliveryMethod(), "MOBILE_QR");
    String bookingChannel = defaultText(ticket.bookingChannel(), "ONLINE");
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
        false,
        null,
        null,
        "NONE",
        null,
        null,
        null,
        null,
        null,
        false,
        false,
        false,
        qrToken);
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
