package com.ticketwar.backend.payment.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/internal/payment-entry/reservations")
public class PaymentEntryReservationCompatibilityController {

  private final PaymentEntryReservationCompatibilityProperties properties;
  private final PaymentEntryReservationCompatibilityService service;

  public PaymentEntryReservationCompatibilityController(
      PaymentEntryReservationCompatibilityProperties properties,
      PaymentEntryReservationCompatibilityService service) {
    this.properties = properties;
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<ReservationPrepareResponse> prepare(
      HttpServletRequest servletRequest, @Valid @RequestBody ReservationPrepareRequest request) {
    requireInternalToken(servletRequest);
    return ResponseEntity.ok(service.prepare(request));
  }

  @PostMapping("/batch")
  public ResponseEntity<ReservationBatchPrepareResponse> prepareBatch(
      HttpServletRequest servletRequest,
      @Valid @RequestBody ReservationBatchPrepareRequest request) {
    requireInternalToken(servletRequest);
    return ResponseEntity.ok(service.prepareBatch(request));
  }

  @GetMapping("/{reservationId}")
  public ResponseEntity<ReservationPrepareResponse> get(
      HttpServletRequest servletRequest,
      @RequestParam Long userId,
      @PathVariable Long reservationId) {
    requireInternalToken(servletRequest);
    return ResponseEntity.ok(service.get(userId, reservationId));
  }

  @PostMapping("/release")
  public ResponseEntity<Void> release(
      HttpServletRequest servletRequest, @Valid @RequestBody ReservationReleaseRequest request) {
    requireInternalToken(servletRequest);
    service.release(request);
    return ResponseEntity.noContent().build();
  }

  private void requireInternalToken(HttpServletRequest request) {
    if (!properties.isConfigured()) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "Payment entry compatibility token is not configured.");
    }
    if (!properties.matches(request.getHeader(properties.getTokenHeader()))) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Internal token is required.");
    }
  }

  public record ReservationPrepareRequest(
      @NotNull Long userId,
      @NotNull Long gameId,
      @NotNull Long seatId,
      @NotNull @PositiveOrZero Integer expectedAmount,
      String ticketType,
      String promotionCode,
      String deliveryMethod) {}

  public record ReservationPrepareItem(
      @NotNull Long seatId,
      @NotNull @PositiveOrZero Integer expectedAmount,
      String ticketType,
      String promotionCode,
      String deliveryMethod) {}

  public record ReservationBatchPrepareRequest(
      @NotNull Long userId,
      @NotNull Long gameId,
      @NotEmpty @Size(max = 2) List<@Valid ReservationPrepareItem> items) {}

  public record ReservationBatchPrepareResponse(List<ReservationPrepareResponse> reservations) {}

  public record ReservationReleaseRequest(
      @NotNull Long userId, @NotEmpty @Size(max = 2) List<@NotNull Long> reservationIds) {}

  public record ReservationPrepareResponse(
      Long reservationId,
      Long userId,
      Long gameId,
      Long seatId,
      Integer priceSnapshot,
      String reservationStatus,
      String seatStatus,
      OffsetDateTime holdExpiresAt,
      String bookingChannel,
      String bookingAudienceType,
      String ticketType,
      String deliveryMethod,
      OffsetDateTime refundableUntil,
      boolean settlementClosed) {}
}
