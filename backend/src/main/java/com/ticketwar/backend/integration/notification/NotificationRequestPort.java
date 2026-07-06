package com.ticketwar.backend.integration.notification;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.resale.entity.ResaleOffer;
import com.ticketwar.backend.ticket.entity.Ticket;
import java.util.Collection;

public interface NotificationRequestPort {

  void notifyPaymentSuccess(Payment payment);

  void notifyPaymentFailed(Payment payment, String reason);

  void notifyPaymentCancelled(Payment payment, String reason);

  void notifyRefundCompleted(Payment payment, String reason);

  void notifyGameCanceled(Game game, Collection<Long> userIds, String reason);

  void notifyGamePostponed(Game game, Collection<Long> userIds, String reason);

  void notifyTicketIssued(Payment payment, Ticket ticket);

  void notifyTicketGiftRequested(Ticket ticket, Long senderUserId, Long recipientUserId);

  void notifyTicketGiftAccepted(Ticket ticket, Long senderUserId, Long recipientUserId);

  void notifyTicketGiftDeclined(Ticket ticket, Long senderUserId, Long recipientUserId);

  void notifyTicketGiftRevoked(Ticket ticket, Long senderUserId, Long recipientUserId);

  void notifyTicketGiftExpired(Ticket ticket, Long senderUserId, Long recipientUserId);

  void notifyResaleOfferIssued(ResaleOffer offer);

  void notifyResaleOfferAccepted(ResaleOffer offer);

  void notifyResaleOfferDeclined(ResaleOffer offer);

  void notifyResaleOfferExpired(ResaleOffer offer);

  void notifyInquiryAnswered(Long userId, Long inquiryId, String subject);
}
