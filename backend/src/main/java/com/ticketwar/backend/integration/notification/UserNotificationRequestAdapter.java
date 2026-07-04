package com.ticketwar.backend.integration.notification;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.notification.service.UserNotificationService;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.resale.entity.ResaleOffer;
import com.ticketwar.backend.ticket.entity.Ticket;
import java.util.Collection;
import org.springframework.stereotype.Component;

@Component
public class UserNotificationRequestAdapter implements NotificationRequestPort {

  private final UserNotificationService userNotificationService;

  public UserNotificationRequestAdapter(UserNotificationService userNotificationService) {
    this.userNotificationService = userNotificationService;
  }

  @Override
  public void notifyGameCanceled(Game game, Collection<Long> userIds, String reason) {
    userNotificationService.notifyGameCanceled(game, userIds, reason);
  }

  @Override
  public void notifyGamePostponed(Game game, Collection<Long> userIds, String reason) {
    userNotificationService.notifyGamePostponed(game, userIds, reason);
  }

  @Override
  public void notifyTicketIssued(Payment payment, Ticket ticket) {
    userNotificationService.notifyTicketIssued(payment, ticket);
  }

  @Override
  public void notifyTicketGiftRequested(Ticket ticket, Long senderUserId, Long recipientUserId) {
    userNotificationService.notifyTicketGiftRequested(ticket, senderUserId, recipientUserId);
  }

  @Override
  public void notifyTicketGiftAccepted(Ticket ticket, Long senderUserId, Long recipientUserId) {
    userNotificationService.notifyTicketGiftAccepted(ticket, senderUserId, recipientUserId);
  }

  @Override
  public void notifyTicketGiftDeclined(Ticket ticket, Long senderUserId, Long recipientUserId) {
    userNotificationService.notifyTicketGiftDeclined(ticket, senderUserId, recipientUserId);
  }

  @Override
  public void notifyTicketGiftRevoked(Ticket ticket, Long senderUserId, Long recipientUserId) {
    userNotificationService.notifyTicketGiftRevoked(ticket, senderUserId, recipientUserId);
  }

  @Override
  public void notifyTicketGiftExpired(Ticket ticket, Long senderUserId, Long recipientUserId) {
    userNotificationService.notifyTicketGiftExpired(ticket, senderUserId, recipientUserId);
  }

  @Override
  public void notifyResaleOfferIssued(ResaleOffer offer) {
    userNotificationService.notifyResaleOfferIssued(offer);
  }

  @Override
  public void notifyResaleOfferAccepted(ResaleOffer offer) {
    userNotificationService.notifyResaleOfferAccepted(offer);
  }

  @Override
  public void notifyResaleOfferDeclined(ResaleOffer offer) {
    userNotificationService.notifyResaleOfferDeclined(offer);
  }

  @Override
  public void notifyResaleOfferExpired(ResaleOffer offer) {
    userNotificationService.notifyResaleOfferExpired(offer);
  }

  @Override
  public void notifyInquiryAnswered(Long userId, Long inquiryId, String subject) {
    userNotificationService.notifyInquiryAnswered(userId, inquiryId, subject);
  }
}
