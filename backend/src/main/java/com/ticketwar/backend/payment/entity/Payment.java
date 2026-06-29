package com.ticketwar.backend.payment.entity;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.global.entity.BaseTimeEntity;
import com.ticketwar.backend.reservation.entity.Reservation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "payments")
public class Payment extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "reservation_id", nullable = false)
  private Reservation reservation;

  @Column(nullable = false, length = 100, unique = true)
  private String paymentRequestId;

  @Column(nullable = false, length = 120, unique = true)
  private String idempotencyKey;

  @Column(nullable = false)
  private Integer amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private PaymentStatus status;

  @Column(nullable = false)
  private OffsetDateTime requestedAt;

  @Column private OffsetDateTime respondedAt;

  @Column private String failReason;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingChannel bookingChannel = BookingChannel.ONLINE;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingAudienceType bookingAudienceType = BookingAudienceType.GENERAL;

  protected Payment() {}

  public Payment(
      Reservation reservation, String paymentRequestId, String idempotencyKey, Integer amount) {
    this.reservation = reservation;
    this.paymentRequestId = paymentRequestId;
    this.idempotencyKey = idempotencyKey;
    this.amount = amount;
    this.status = PaymentStatus.READY;
    this.requestedAt = OffsetDateTime.now();
    this.bookingChannel = reservation.getBookingChannel();
    this.bookingAudienceType = reservation.getBookingAudienceType();
  }

  public Long getId() {
    return id;
  }

  public Reservation getReservation() {
    return reservation;
  }

  public String getPaymentRequestId() {
    return paymentRequestId;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public Integer getAmount() {
    return amount;
  }

  public PaymentStatus getStatus() {
    return status;
  }

  public OffsetDateTime getRequestedAt() {
    return requestedAt;
  }

  public OffsetDateTime getRespondedAt() {
    return respondedAt;
  }

  public String getFailReason() {
    return failReason;
  }

  public BookingChannel getBookingChannel() {
    return bookingChannel;
  }

  public BookingAudienceType getBookingAudienceType() {
    return bookingAudienceType;
  }

  public void markSuccess() {
    this.status = PaymentStatus.SUCCESS;
    this.respondedAt = OffsetDateTime.now();
    this.failReason = null;
  }

  public void markFailed(String reason) {
    this.status = PaymentStatus.FAILED;
    this.respondedAt = OffsetDateTime.now();
    this.failReason = reason;
  }

  public void markCancelled(String reason) {
    this.status = PaymentStatus.CANCELLED;
    this.respondedAt = OffsetDateTime.now();
    this.failReason = reason;
  }
}
