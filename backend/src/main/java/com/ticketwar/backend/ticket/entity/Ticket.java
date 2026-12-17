package com.ticketwar.backend.ticket.entity;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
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

  @Column(nullable = false, length = 100)
  private String paymentRequestId;

  @Column(nullable = false)
  private Long userId;

  @Column(nullable = false)
  private Long gameId;

  @Column(nullable = false)
  private Long seatId;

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

  @Column private Long ownerUserId;

  @Column private Long giftedFromUserId;

  @Column private Long giftedToUserId;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private TicketGiftStatus giftStatus;

  @Column private OffsetDateTime giftRequestedAt;

  @Column private OffsetDateTime giftRespondedAt;

  @Column private OffsetDateTime giftExpiresAt;

  @Column private OffsetDateTime giftedAt;

  @Column(length = 255)
  private String giftMessage;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingChannel bookingChannel = BookingChannel.ONLINE;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingAudienceType bookingAudienceType = BookingAudienceType.GENERAL;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private TicketDeliveryMethod deliveryMethod = TicketDeliveryMethod.MOBILE_QR;

  protected Ticket() {}

  public Ticket(Reservation reservation, Payment payment, String ticketNumber, String qrNonce) {
    this.reservation = reservation;
    this.payment = payment;
    this.ticketNumber = ticketNumber;
    this.paymentRequestId = payment.getPaymentRequestId();
    this.userId = reservation.getUserId();
    this.gameId = reservation.getGame().getId();
    this.seatId = reservation.getSeat().getId();
    this.qrNonce = qrNonce;
    this.status = TicketStatus.ISSUED;
    this.issuedAt = OffsetDateTime.now();
    this.bookingChannel = reservation.getBookingChannel();
    this.bookingAudienceType = reservation.getBookingAudienceType();
    this.deliveryMethod = reservation.getDeliveryMethod();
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

  public String getPaymentRequestId() {
    return paymentRequestId;
  }

  public Long getUserId() {
    return userId;
  }

  public Long getGameId() {
    return gameId;
  }

  public Long getSeatId() {
    return seatId;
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

  public TicketGiftStatus getGiftStatus() {
    return giftStatus == null ? TicketGiftStatus.NONE : giftStatus;
  }

  public OffsetDateTime getGiftRequestedAt() {
    return giftRequestedAt;
  }

  public OffsetDateTime getGiftRespondedAt() {
    return giftRespondedAt;
  }

  public OffsetDateTime getGiftExpiresAt() {
    return giftExpiresAt;
  }

  public OffsetDateTime getGiftedAt() {
    return giftedAt;
  }

  public String getGiftMessage() {
    return giftMessage;
  }

  public BookingChannel getBookingChannel() {
    return bookingChannel;
  }

  public BookingAudienceType getBookingAudienceType() {
    return bookingAudienceType;
  }

  public TicketDeliveryMethod getDeliveryMethod() {
    return deliveryMethod == null ? TicketDeliveryMethod.MOBILE_QR : deliveryMethod;
  }

  public boolean supportsMobileQr() {
    return getDeliveryMethod().supportsMobileQr();
  }

  public boolean isGifted() {
    return getGiftStatus() == TicketGiftStatus.ACCEPTED;
  }

  public boolean isGiftPending() {
    return getGiftStatus() == TicketGiftStatus.PENDING;
  }

  public boolean isGiftExpired(OffsetDateTime now) {
    return isGiftPending() && giftExpiresAt != null && !giftExpiresAt.isAfter(now);
  }

  public Long getCurrentOwnerUserId() {
    return ownerUserId != null ? ownerUserId : userId;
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

  public void requestGift(
      Long fromUserId,
      Long toUserId,
      String message,
      OffsetDateTime requestedAt,
      OffsetDateTime expiresAt) {
    this.giftedFromUserId = fromUserId;
    this.giftedToUserId = toUserId;
    this.giftStatus = TicketGiftStatus.PENDING;
    this.giftRequestedAt = requestedAt;
    this.giftRespondedAt = null;
    this.giftExpiresAt = expiresAt;
    this.giftedAt = null;
    this.giftMessage = normalizeGiftMessage(message);
  }

  public void acceptGift(OffsetDateTime acceptedAt, String newQrNonce) {
    this.ownerUserId = giftedToUserId;
    this.giftStatus = TicketGiftStatus.ACCEPTED;
    this.giftRespondedAt = acceptedAt;
    this.giftExpiresAt = null;
    this.giftedAt = acceptedAt;
    this.qrNonce = newQrNonce;
  }

  public void declineGift(OffsetDateTime declinedAt) {
    this.giftStatus = TicketGiftStatus.DECLINED;
    this.giftRespondedAt = declinedAt;
    this.giftExpiresAt = null;
    this.giftedAt = null;
  }

  public boolean hasCompletedGiftTransfer() {
    return giftedAt != null
        || getGiftStatus() == TicketGiftStatus.ACCEPTED
        || getGiftStatus() == TicketGiftStatus.RETURNED
        || !java.util.Objects.equals(getCurrentOwnerUserId(), userId);
  }

  public void returnGift(OffsetDateTime returnedAt, String newQrNonce) {
    this.ownerUserId = giftedFromUserId;
    this.giftStatus = TicketGiftStatus.RETURNED;
    this.giftRespondedAt = returnedAt;
    this.giftExpiresAt = null;
    this.qrNonce = newQrNonce;
  }

  public void revokeGift(OffsetDateTime revokedAt) {
    this.giftStatus = TicketGiftStatus.REVOKED;
    this.giftRespondedAt = revokedAt;
    this.giftExpiresAt = null;
    this.giftedAt = null;
  }

  public void expireGift(OffsetDateTime expiredAt) {
    this.giftStatus = TicketGiftStatus.EXPIRED;
    this.giftRespondedAt = expiredAt;
    this.giftExpiresAt = null;
    this.giftedAt = null;
  }

  private String normalizeGiftMessage(String message) {
    if (message == null || message.isBlank()) {
      return null;
    }
    String normalized = message.trim();
    return normalized.length() > 255 ? normalized.substring(0, 255) : normalized;
  }
}
