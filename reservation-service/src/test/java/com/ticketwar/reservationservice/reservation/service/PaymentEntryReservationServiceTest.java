package com.ticketwar.reservationservice.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldResponseDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationGamePaymentPolicy;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentEntryReservationServiceTest {

  @Mock private ReservationHoldService reservationHoldService;
  @Mock private ReservationOperationService reservationOperationService;
  @Mock private ReservationCommandStore commandStore;

  private PaymentEntryReservationService service;

  @BeforeEach
  void setUp() {
    service =
        new PaymentEntryReservationService(
            reservationHoldService,
            reservationOperationService,
            commandStore,
            java.time.Clock.fixed(
                java.time.Instant.parse("2026-07-13T00:00:00Z"), java.time.ZoneOffset.UTC));
  }

  @Test
  void prepare_shouldReturnReservationOwnedPaymentPolicySnapshot() {
    OffsetDateTime startsAt = OffsetDateTime.parse("2026-08-01T10:00:00Z");
    when(reservationHoldService.hold(eq(42L), any(), eq(null)))
        .thenReturn(
            new ReservationHoldResponseDto(
                900L,
                7L,
                101L,
                "HELD",
                startsAt.minusMinutes(20),
                12000,
                12000,
                0,
                "ADULT",
                null,
                null,
                0,
                "MOBILE_QR",
                "모바일 QR",
                "모바일 QR로 입장할 수 있습니다."));
    when(commandStore.findById(900L)).thenReturn(Optional.of(reservation()));
    when(commandStore.findGamePaymentPolicy(7L))
        .thenReturn(Optional.of(new ReservationGamePaymentPolicy(7L, startsAt, 30, true)));

    var response =
        service.prepare(
            new PaymentEntryReservationRequestDto(
                42L, 7L, 101L, 12000, "ADULT", null, "MOBILE_QR"));

    assertThat(response.reservationId()).isEqualTo(900L);
    assertThat(response.refundableUntil()).isEqualTo(startsAt.minusMinutes(30));
    assertThat(response.settlementClosed()).isTrue();
    verify(reservationOperationService).markPaymentPendingForUser(42L, 900L);
  }

  @Test
  void prepareHeld_shouldReuseOwnedHoldWithoutCreatingOrRenewingIt() {
    when(commandStore.findByIdForUpdate(900L)).thenReturn(Optional.of(reservation()));
    when(commandStore.findById(900L)).thenReturn(Optional.of(reservation()));
    var response = service.prepareHeldBatch(heldRequest(42L));
    assertThat(response.reservations().getFirst().holdExpiresAt())
        .isEqualTo(reservation().holdExpiresAt());
    verify(reservationOperationService).markPaymentPendingForUser(42L, 900L);
    verifyNoInteractions(reservationHoldService);
    verify(commandStore).updateCheckoutOptions(eq(900L), eq("ADULT"), eq("MOBILE_QR"), any());
  }

  @Test
  void prepareHeld_shouldRejectExpiredHoldWithoutRenewal() {
    service =
        new PaymentEntryReservationService(
            reservationHoldService,
            reservationOperationService,
            commandStore,
            java.time.Clock.fixed(
                java.time.Instant.parse("2026-08-01T09:40:00Z"), java.time.ZoneOffset.UTC));
    when(commandStore.findByIdForUpdate(900L)).thenReturn(Optional.of(reservation()));
    assertThatThrownBy(() -> service.prepareHeldBatch(heldRequest(42L)))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("409");
    verifyNoInteractions(reservationHoldService, reservationOperationService);
  }

  @Test
  void prepareHeld_shouldRejectAnotherUsersHold() {
    when(commandStore.findByIdForUpdate(900L)).thenReturn(Optional.of(reservation()));
    assertThatThrownBy(() -> service.prepareHeldBatch(heldRequest(99L)))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("404");
    verifyNoInteractions(reservationHoldService, reservationOperationService);
  }

  @Test
  void prepareHeld_shouldApplyServerQuotedDiscountBeforeMarkingPending() {
    var coupons =
        org.mockito.Mockito.mock(com.ticketwar.reservationservice.coupon.CouponService.class);
    var quote =
        new com.ticketwar.reservationservice.coupon.CouponService.Quote(
            java.util.List.of(
                new com.ticketwar.reservationservice.coupon.CouponService.PriceItem(
                    900L, 12000, 1000, 1000, 11000)),
            11000,
            1000,
            false);
    var clock =
        java.time.Clock.fixed(
            java.time.Instant.parse("2026-07-13T00:00:00Z"), java.time.ZoneOffset.UTC);
    var priced =
        new PaymentEntryReservationService(
            reservationHoldService, reservationOperationService, commandStore, clock, coupons);
    when(commandStore.findByIdForUpdate(900L)).thenReturn(Optional.of(reservation()));
    when(commandStore.findById(900L)).thenReturn(Optional.of(reservation()));
    when(coupons.price(eq(42L), any(), eq("ADULT"), eq("WELCOME"), eq("MOBILE_QR"), eq(false)))
        .thenReturn(quote);
    var request =
        new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto(
            42L,
            7L,
            java.util.List.of(
                new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationItemDto(
                    101L, 11000, "ADULT", "WELCOME", "MOBILE_QR", 900L)));
    priced.prepareHeldBatch(request);
    verify(coupons).price(eq(42L), any(), eq("ADULT"), eq("WELCOME"), eq("MOBILE_QR"), eq(true));
    verify(reservationOperationService).markPaymentPendingForUser(42L, 900L);
  }

  @Test
  void prepareHeld_shouldRejectStaleClientAmountWithoutApplyingDiscount() {
    var coupons =
        org.mockito.Mockito.mock(com.ticketwar.reservationservice.coupon.CouponService.class);
    var quote =
        new com.ticketwar.reservationservice.coupon.CouponService.Quote(
            java.util.List.of(
                new com.ticketwar.reservationservice.coupon.CouponService.PriceItem(
                    900L, 12000, 1000, 1000, 11000)),
            11000,
            1000,
            false);
    var clock =
        java.time.Clock.fixed(
            java.time.Instant.parse("2026-07-13T00:00:00Z"), java.time.ZoneOffset.UTC);
    var priced =
        new PaymentEntryReservationService(
            reservationHoldService, reservationOperationService, commandStore, clock, coupons);
    when(commandStore.findByIdForUpdate(900L)).thenReturn(Optional.of(reservation()));
    when(coupons.price(eq(42L), any(), eq("ADULT"), eq(null), eq("MOBILE_QR"), eq(false)))
        .thenReturn(quote);
    assertThatThrownBy(() -> priced.prepareHeldBatch(heldRequest(42L)))
        .hasMessageContaining("Price changed");
    org.mockito.Mockito.verify(coupons, org.mockito.Mockito.never())
        .price(any(), any(), any(), any(), any(), eq(true));
    verifyNoInteractions(reservationOperationService);
  }

  private com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto
      heldRequest(Long userId) {
    return new com.ticketwar.reservationservice.reservation.dto
        .PaymentEntryReservationBatchRequestDto(
        userId,
        7L,
        java.util.List.of(
            new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationItemDto(
                101L, 12000, "ADULT", null, "MOBILE_QR", 900L)));
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.CsvSource({"ADULT,MOBILE_QR", "DISABLED,PAPER_PICKUP"})
  void pendingCheckoutRetainsOmittedOptionsWithoutRenewingOrRepricing(
      String ticketType, String deliveryMethod) {
    var coupons =
        org.mockito.Mockito.mock(com.ticketwar.reservationservice.coupon.CouponService.class);
    var pending = pendingReservation(ticketType, deliveryMethod);
    when(commandStore.findByIdForUpdate(900L)).thenReturn(Optional.of(pending));
    when(commandStore.findById(900L)).thenReturn(Optional.of(pending));
    var request =
        new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto(
            42L,
            7L,
            java.util.List.of(
                new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationItemDto(
                    101L, 12000, null, null, null, 900L)));
    var response = pricedService(coupons).prepareHeldBatch(request);
    assertThat(response.reservations().getFirst().holdExpiresAt())
        .isEqualTo(pending.holdExpiresAt());
    assertThat(response.reservations().getFirst().deliveryMethod()).isEqualTo(deliveryMethod);
    verify(commandStore, org.mockito.Mockito.never())
        .updateCheckoutOptions(any(), any(), any(), any());
    verifyNoInteractions(coupons, reservationOperationService, reservationHoldService);
  }

  @Test
  void pendingCheckoutAllowsDeliveryOnlyChangeWithoutRepricingOrRenewal() {
    var coupons =
        org.mockito.Mockito.mock(com.ticketwar.reservationservice.coupon.CouponService.class);
    var pending = pendingReservation("ADULT", "PAPER_PICKUP");
    when(commandStore.findByIdForUpdate(900L)).thenReturn(Optional.of(pending));
    when(commandStore.findById(900L)).thenReturn(Optional.of(pending));
    when(coupons.policies())
        .thenReturn(
            java.util.List.of(
                new com.ticketwar.reservationservice.coupon.CouponService.DiscountPolicy(
                    "ADULT", 0, false)));
    pricedService(coupons).prepareHeldBatch(heldRequest(42L));
    verify(commandStore).updateCheckoutOptions(eq(900L), eq("ADULT"), eq("MOBILE_QR"), any());
    org.mockito.Mockito.verify(coupons, org.mockito.Mockito.never())
        .price(any(), any(), any(), any(), any(), any(Boolean.class));
    verifyNoInteractions(reservationHoldService, reservationOperationService);
  }

  @Test
  void pendingProofDiscountCannotSwitchToMobileQr() {
    var coupons =
        org.mockito.Mockito.mock(com.ticketwar.reservationservice.coupon.CouponService.class);
    when(commandStore.findByIdForUpdate(900L))
        .thenReturn(Optional.of(pendingReservation("DISABLED", "PAPER_PICKUP")));
    when(coupons.policies())
        .thenReturn(
            java.util.List.of(
                new com.ticketwar.reservationservice.coupon.CouponService.DiscountPolicy(
                    "DISABLED", 50, true)));
    var request =
        new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto(
            42L,
            7L,
            java.util.List.of(
                new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationItemDto(
                    101L, 12000, "DISABLED", null, "MOBILE_QR", 900L)));
    assertThatThrownBy(() -> pricedService(coupons).prepareHeldBatch(request))
        .hasMessageContaining("proof");
    verify(commandStore, org.mockito.Mockito.never())
        .updateCheckoutOptions(any(), any(), any(), any());
  }

  @Test
  void pendingCheckoutStillRejectsCouponChanges() {
    var coupons =
        org.mockito.Mockito.mock(com.ticketwar.reservationservice.coupon.CouponService.class);
    when(commandStore.findByIdForUpdate(900L))
        .thenReturn(Optional.of(pendingReservation("ADULT", "MOBILE_QR")));
    var request =
        new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto(
            42L,
            7L,
            java.util.List.of(
                new com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationItemDto(
                    101L, 12000, "ADULT", "CHANGED", "MOBILE_QR", 900L)));
    assertThatThrownBy(() -> pricedService(coupons).prepareHeldBatch(request))
        .hasMessageContaining("cannot be repriced");
    verifyNoInteractions(coupons, reservationOperationService);
  }

  private PaymentEntryReservationService pricedService(
      com.ticketwar.reservationservice.coupon.CouponService coupons) {
    return new PaymentEntryReservationService(
        reservationHoldService,
        reservationOperationService,
        commandStore,
        java.time.Clock.fixed(
            java.time.Instant.parse("2026-07-13T00:00:00Z"), java.time.ZoneOffset.UTC),
        coupons);
  }

  private ReservationRecord pendingReservation(String ticketType, String delivery) {
    var hold = reservation();
    return new ReservationRecord(
        hold.reservationId(),
        hold.userId(),
        hold.gameId(),
        hold.seatId(),
        ReservationStatus.PAYMENT_PENDING,
        "HELD",
        hold.holdExpiresAt(),
        null,
        null,
        null,
        "ONLINE",
        "GENERAL",
        12000,
        ticketType,
        delivery);
  }

  @Test
  void release_shouldDelegateEveryReservationToOwnedHoldRelease() {
    service.release(42L, java.util.List.of(900L, 901L), "trace-1");

    verify(reservationOperationService).releaseHoldForUser(42L, 900L, "trace-1");
    verify(reservationOperationService).releaseHoldForUser(42L, 901L, "trace-1");
  }

  private ReservationRecord reservation() {
    return new ReservationRecord(
        900L,
        42L,
        7L,
        101L,
        ReservationStatus.HOLDING,
        "HELD",
        OffsetDateTime.parse("2026-08-01T09:40:00Z"),
        null,
        null,
        null,
        "ONLINE",
        "GENERAL",
        12000,
        "ADULT",
        "MOBILE_QR");
  }
}
