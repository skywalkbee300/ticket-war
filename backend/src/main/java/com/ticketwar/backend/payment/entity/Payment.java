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

  @Column(nullable = false)
  private Long gameId;

  @Column(nullable = false)
  private Long seatId;

  @Column(nullable = false)
  private Long userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private PaymentStatus status;

  @Column(nullable = false)
  private OffsetDateTime requestedAt;

  @Column private OffsetDateTime respondedAt;

  @Column private String failReason;

  @Column(nullable = false, length = 50)
  private String providerCode = "TICKET_WAR_SANDBOX";

  @Column(length = 120)
  private String providerTransactionId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private PaymentMethodType paymentMethodType = PaymentMethodType.UNKNOWN;

  @Column(length = 80)
  private String paymentMethodLabel;

  @Column(length = 80)
  private String receiptNumber;

  @Column private Integer supplyAmount;

  @Column private Integer vatAmount;

  @Column(nullable = false)
  private boolean cashReceiptRequested = false;

  @Column(nullable = false)
  private boolean taxInvoiceRequested = false;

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
    this.gameId = reservation.getGame().getId();
    this.seatId = reservation.getSeat().getId();
    this.userId = reservation.getUserId();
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

  public Long getGameId() {
    return gameId;
  }

  public Long getSeatId() {
    return seatId;
  }

  public Long getUserId() {
    return userId;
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

  public String getProviderCode() {
    return providerCode;
  }

  public String getProviderTransactionId() {
    return providerTransactionId;
  }

  public PaymentMethodType getPaymentMethodType() {
    return paymentMethodType;
  }

  public String getPaymentMethodLabel() {
    return paymentMethodLabel;
  }

  public String getReceiptNumber() {
    return receiptNumber;
  }

  public Integer getSupplyAmount() {
    return supplyAmount;
  }

  public Integer getVatAmount() {
    return vatAmount;
  }

  public boolean isCashReceiptRequested() {
    return cashReceiptRequested;
  }

  public boolean isTaxInvoiceRequested() {
    return taxInvoiceRequested;
  }

  public void applyProviderMetadata(PaymentProviderMetadata metadata) {
    if (metadata == null || !metadata.hasProviderPayload()) {
      return;
    }
    if (hasText(metadata.providerCode())) {
      this.providerCode = metadata.providerCode().trim();
    }
    if (hasText(metadata.providerTransactionId())) {
      this.providerTransactionId = metadata.providerTransactionId().trim();
    }
    if (metadata.paymentMethodType() != null) {
      this.paymentMethodType = metadata.paymentMethodType();
    }
    if (hasText(metadata.paymentMethodLabel())) {
      this.paymentMethodLabel = metadata.paymentMethodLabel().trim();
    }
    if (hasText(metadata.receiptNumber())) {
      this.receiptNumber = metadata.receiptNumber().trim();
    }
    if (metadata.supplyAmount() != null) {
      this.supplyAmount = metadata.supplyAmount();
    }
    if (metadata.vatAmount() != null) {
      this.vatAmount = metadata.vatAmount();
    }
    if (metadata.cashReceiptRequested() != null) {
      this.cashReceiptRequested = metadata.cashReceiptRequested();
    }
    if (metadata.taxInvoiceRequested() != null) {
      this.taxInvoiceRequested = metadata.taxInvoiceRequested();
    }
  }

  public void ensureOperationalProofDefaults() {
    if (!hasText(providerCode)) {
      providerCode = "TICKET_WAR_SANDBOX";
    }
    if (paymentMethodType == null) {
      paymentMethodType = PaymentMethodType.UNKNOWN;
    }
    if (!hasText(paymentMethodLabel) && paymentMethodType != PaymentMethodType.UNKNOWN) {
      paymentMethodLabel = paymentMethodType.name();
    }
    if (!hasText(receiptNumber)) {
      receiptNumber = "TW-" + paymentRequestId;
    }
    if (supplyAmount == null || vatAmount == null) {
      int normalizedAmount = amount == null ? 0 : Math.max(0, amount);
      int calculatedVat = Math.round(normalizedAmount / 11.0f);
      vatAmount = vatAmount == null ? calculatedVat : vatAmount;
      supplyAmount = supplyAmount == null ? normalizedAmount - vatAmount : supplyAmount;
    }
  }

  public void markSuccess() {
    ensureOperationalProofDefaults();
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

  private boolean hasText(String value) {
    return value != null && !value.isBlank();
  }
}
