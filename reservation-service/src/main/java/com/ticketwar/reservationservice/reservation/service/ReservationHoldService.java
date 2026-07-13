package com.ticketwar.reservationservice.reservation.service;

import com.ticketwar.reservationservice.reservation.config.ReservationHoldProperties;
import com.ticketwar.reservationservice.reservation.domain.SeatStatus;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldBatchRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldBatchResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldResponseDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import com.ticketwar.reservationservice.reservation.repository.SeatCatalogRecord;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReservationHoldService {

  private final ReservationCommandStore commandStore;
  private final ReservationHoldLockService lockService;
  private final ReservationHoldProperties properties;
  private final Clock clock;

  public ReservationHoldService(
      ReservationCommandStore commandStore,
      ReservationHoldLockService lockService,
      ReservationHoldProperties properties,
      Clock clock) {
    this.commandStore = commandStore;
    this.lockService = lockService;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional
  public ReservationHoldResponseDto hold(
      Long userId, ReservationHoldRequestDto request, Long gatewayGameId) {
    requireUser(userId);
    validateGameHeader(request.gameId(), gatewayGameId);
    ReservationHoldBatchResponseDto batch =
        holdInternal(
            userId,
            new ReservationHoldBatchRequestDto(
                request.gameId(),
                List.of(request.seatId()),
                request.ticketType(),
                request.promotionCode(),
                request.deliveryMethod(),
                request.expectedPriceSnapshot()));
    return batch.holds().getFirst();
  }

  @Transactional
  public ReservationHoldBatchResponseDto holdBatch(
      Long userId, ReservationHoldBatchRequestDto request, Long gatewayGameId) {
    requireUser(userId);
    validateGameHeader(request.gameId(), gatewayGameId);
    return holdInternal(userId, request);
  }

  private ReservationHoldBatchResponseDto holdInternal(
      Long userId, ReservationHoldBatchRequestDto request) {
    List<Long> seatIds = normalizeSeatIds(request.seatIds());
    OffsetDateTime now = OffsetDateTime.now(clock);
    List<SeatCatalogRecord> seats =
        commandStore.findSeatCatalogForUpdate(request.gameId(), seatIds);
    if (seats.size() != seatIds.size()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Seat projection not found.");
    }

    List<ReservationRecord> existing = new ArrayList<>();
    for (SeatCatalogRecord seat : seats) {
      validateSeat(seat, request.expectedPriceSnapshot(), now);
      commandStore
          .findActiveBySeatForUpdate(seat.seatId(), now)
          .ifPresent(
              reservation -> {
                if (!reservation.userId().equals(userId)) {
                  throw new ResponseStatusException(HttpStatus.CONFLICT, "Seat is already held.");
                }
                existing.add(reservation);
              });
    }

    long newSeatCount = seatIds.size() - existing.size();
    if (commandStore.countActiveHoldsByUserId(userId, now) + newSeatCount
        > properties.getMaxPerUser()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Hold limit exceeded.");
    }

    lockService.acquireOrThrow(seatIds, userId, properties.getSeconds());
    List<Long> newlyOwnedSeatIds =
        seats.stream()
            .filter(
                seat ->
                    existing.stream()
                        .noneMatch(reservation -> reservation.seatId().equals(seat.seatId())))
            .map(SeatCatalogRecord::seatId)
            .toList();
    try {
      OffsetDateTime expiresAt = now.plusSeconds(properties.getSeconds());
      List<ReservationRecord> result = new ArrayList<>();
      for (SeatCatalogRecord seat : seats) {
        ReservationRecord reservation =
            commandStore.findActiveBySeatForUpdate(seat.seatId(), now).orElse(null);
        if (reservation == null) {
          reservation =
              commandStore.insertHold(
                  userId,
                  request.gameId(),
                  seat.seatId(),
                  expiresAt,
                  seat.price(),
                  defaultText(request.ticketType(), "ADULT"),
                  normalize(request.promotionCode()),
                  defaultText(request.deliveryMethod(), "MOBILE_QR"),
                  now);
        }
        result.add(reservation);
      }
      result.sort(
          (left, right) ->
              Integer.compare(seatIds.indexOf(left.seatId()), seatIds.indexOf(right.seatId())));
      return new ReservationHoldBatchResponseDto(
          request.gameId(), result.stream().map(this::toResponse).toList());
    } catch (RuntimeException exception) {
      lockService.release(newlyOwnedSeatIds, userId);
      throw exception;
    }
  }

  private void validateSeat(SeatCatalogRecord seat, Integer expectedPrice, OffsetDateTime now) {
    if (seat.status() == SeatStatus.BOOKED) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Seat is already booked.");
    }
    if (seat.status() != SeatStatus.AVAILABLE && seat.status() != SeatStatus.HELD) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Seat is not holdable.");
    }
    if (seat.bookingOpenAt() != null && now.isBefore(seat.bookingOpenAt())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation is not open.");
    }
    if (seat.bookingCloseAt() != null && !now.isBefore(seat.bookingCloseAt())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation is closed.");
    }
    if (expectedPrice != null && !expectedPrice.equals(seat.price())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation price changed.");
    }
  }

  private List<Long> normalizeSeatIds(List<Long> seatIds) {
    if (seatIds == null
        || seatIds.isEmpty()
        || seatIds.stream().anyMatch(id -> id == null || id <= 0)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Seat ids are required.");
    }
    if (seatIds.size() > properties.getMaxPerUser()
        || new HashSet<>(seatIds).size() != seatIds.size()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid seat selection.");
    }
    return List.copyOf(seatIds);
  }

  private void validateGameHeader(Long requestGameId, Long gatewayGameId) {
    if (gatewayGameId != null && !gatewayGameId.equals(requestGameId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Queue game does not match request.");
    }
  }

  private void requireUser(Long userId) {
    if (userId == null || userId <= 0) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is required.");
    }
  }

  private ReservationHoldResponseDto toResponse(ReservationRecord reservation) {
    return new ReservationHoldResponseDto(
        reservation.reservationId(),
        reservation.gameId(),
        reservation.seatId(),
        reservation.seatStatus(),
        reservation.holdExpiresAt(),
        reservation.priceSnapshot(),
        reservation.basePriceSnapshot(),
        reservation.discountAmountSnapshot(),
        reservation.ticketType(),
        reservation.pricingPolicyName(),
        reservation.promotionCode(),
        reservation.promotionDiscountAmountSnapshot(),
        reservation.deliveryMethod(),
        deliveryLabel(reservation.deliveryMethod()),
        deliveryGuide(reservation.deliveryMethod()));
  }

  private String deliveryLabel(String deliveryMethod) {
    return "BOX_OFFICE_PAPER".equals(deliveryMethod) ? "현장 종이 티켓" : "모바일 QR";
  }

  private String deliveryGuide(String deliveryMethod) {
    return "BOX_OFFICE_PAPER".equals(deliveryMethod)
        ? "현장에서 종이 티켓으로 수령합니다."
        : "모바일 QR로 입장할 수 있습니다.";
  }

  private String defaultText(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  private String normalize(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
