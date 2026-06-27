package com.ticketwar.backend.ticket.entity;

import com.ticketwar.backend.global.entity.BaseTimeEntity;
import com.ticketwar.backend.payment.entity.Payment;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "tickets")
public class Ticket extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "reservation_id", nullable = false, unique = true)
  private Reservation reservation;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "payment_id", nullable = false, unique = true)
  private Payment payment;

  @Column(nullable = false, length = 80, unique = true)
  private String ticketNumber;

  @Column(nullable = false, length = 120)
  private String qrNonce;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private TicketStatus status;

  @Column(nullable = false)
  private OffsetDateTime issuedAt;

  @Column private OffsetDateTime checkedInAt;

  @Column(length = 80)
  private String checkedInGate;

  @Column private Long checkedInByAdminId;

  @Column private OffsetDateTime cancelledAt;

  @Column private Long giftedFromUserId;

  @Column private Long giftedToUserId;

  @Column private OffsetDateTime giftedAt;

  @Column(length = 255)
  private String giftMessage;

  protected Ticket() {}

  public Ticket(Reservation reservation, Payment payment, String ticketNumber, String qrNonce) {
    this.reservation = reservation;
    this.payment = payment;
    this.ticketNumber = ticketNumber;
    this.qrNonce = qrNonce;
    this.status = TicketStatus.ISSUED;
    this.issuedAt = OffsetDateTime.now();
  }

  public Long getId() {
    return id;
  }

  public Reservation getReservation() {
    return reservation;
  }

  public Payment getPayment() {
    return payment;
  }

  public String getTicketNumber() {
    return ticketNumber;
  }

  public String getQrNonce() {
    return qrNonce;
  }

  public TicketStatus getStatus() {
    return status;
  }

  public OffsetDateTime getIssuedAt() {
    return issuedAt;
  }

  public OffsetDateTime getCheckedInAt() {
    return checkedInAt;
  }

  public String getCheckedInGate() {
    return checkedInGate;
  }

  public Long getCheckedInByAdminId() {
    return checkedInByAdminId;
  }

  public OffsetDateTime getCancelledAt() {
    return cancelledAt;
  }

  public Long getGiftedFromUserId() {
    return giftedFromUserId;
  }

  public Long getGiftedToUserId() {
    return giftedToUserId;
  }

  public OffsetDateTime getGiftedAt() {
    return giftedAt;
  }

  public String getGiftMessage() {
    return giftMessage;
  }

  public boolean isGifted() {
    return giftedAt != null;
  }

  public Long getCurrentOwnerUserId() {
    return giftedToUserId != null ? giftedToUserId : reservation.getUserId();
  }

  public void markCheckedIn(Long adminId, String gate) {
    this.status = TicketStatus.CHECKED_IN;
    this.checkedInAt = OffsetDateTime.now();
    this.checkedInByAdminId = adminId;
    this.checkedInGate = gate;
  }

  public void markCancelled() {
    this.status = TicketStatus.CANCELLED;
    this.cancelledAt = OffsetDateTime.now();
  }

  public void markGifted(Long fromUserId, Long toUserId, String message, String newQrNonce) {
    this.giftedFromUserId = fromUserId;
    this.giftedToUserId = toUserId;
    this.giftedAt = OffsetDateTime.now();
    this.giftMessage = normalizeGiftMessage(message);
    this.qrNonce = newQrNonce;
  }

  private String normalizeGiftMessage(String message) {
    if (message == null || message.isBlank()) {
      return null;
    }
    String normalized = message.trim();
    return normalized.length() > 255 ? normalized.substring(0, 255) : normalized;
  }
}
