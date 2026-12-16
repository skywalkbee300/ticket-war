package com.ticketwar.reservationservice.reservation.controller;

import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchResponseDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationReleaseRequestDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationOperationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationOperationResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotUpsertRequestDto;
import com.ticketwar.reservationservice.reservation.service.PaymentEntryReservationService;
import com.ticketwar.reservationservice.reservation.service.ReservationOperationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/reservations")
public class InternalReservationController {

  private final ReservationOperationService reservationOperationService;
  private final PaymentEntryReservationService paymentEntryReservationService;

  public InternalReservationController(
      ReservationOperationService reservationOperationService,
      PaymentEntryReservationService paymentEntryReservationService) {
    this.reservationOperationService = reservationOperationService;
    this.paymentEntryReservationService = paymentEntryReservationService;
  }

  @GetMapping("/{reservationId}")
  public ReservationSnapshotResponseDto getReservation(@PathVariable Long reservationId) {
    return reservationOperationService.getReservation(reservationId);
  }

  @PostMapping("/snapshots")
  public ReservationSnapshotResponseDto syncSnapshot(
      @Valid @RequestBody ReservationSnapshotUpsertRequestDto request) {
    return reservationOperationService.syncSnapshot(request);
  }

  @PostMapping("/{reservationId}/confirm")
  public ReservationOperationResponseDto confirm(
      @PathVariable Long reservationId,
      @RequestBody(required = false) ReservationOperationRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return reservationOperationService.confirm(reservationId, request, traceId);
  }

  @PostMapping("/{reservationId}/cancel")
  public ReservationOperationResponseDto cancel(
      @PathVariable Long reservationId,
      @RequestBody(required = false) ReservationOperationRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return reservationOperationService.cancel(reservationId, request, traceId);
  }

  @PostMapping("/{reservationId}/expire")
  public ReservationOperationResponseDto expire(
      @PathVariable Long reservationId,
      @RequestBody(required = false) ReservationOperationRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return reservationOperationService.expire(reservationId, request, traceId);
  }

  @PostMapping("/payment-events")
  public ReservationPaymentEventResponseDto handlePaymentEvent(
      @RequestBody ReservationPaymentEventRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return reservationOperationService.handlePaymentEvent(request, traceId);
  }

  @PostMapping("/payment-entry/prepare")
  public PaymentEntryReservationResponseDto preparePaymentEntry(
      @Valid @RequestBody PaymentEntryReservationRequestDto request) {
    return paymentEntryReservationService.prepare(request);
  }

  @PostMapping("/payment-entry/prepare/batch")
  public PaymentEntryReservationBatchResponseDto preparePaymentEntryBatch(
      @Valid @RequestBody PaymentEntryReservationBatchRequestDto request) {
    return paymentEntryReservationService.prepareBatch(request);
  }

  @PostMapping("/payment-entry/prepare/held/batch")
  public PaymentEntryReservationBatchResponseDto prepareHeldPaymentEntryBatch(
      @Valid @RequestBody PaymentEntryReservationBatchRequestDto request) {
    return paymentEntryReservationService.prepareHeldBatch(request);
  }

  @GetMapping("/payment-entry/{reservationId}")
  public PaymentEntryReservationResponseDto getPaymentEntryReservation(
      @PathVariable Long reservationId, @RequestParam Long userId) {
    return paymentEntryReservationService.getOwned(userId, reservationId);
  }

  @PostMapping("/payment-entry/release")
  public void releasePaymentEntryReservations(
      @Valid @RequestBody PaymentEntryReservationReleaseRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    paymentEntryReservationService.release(request.userId(), request.reservationIds(), traceId);
  }
}
