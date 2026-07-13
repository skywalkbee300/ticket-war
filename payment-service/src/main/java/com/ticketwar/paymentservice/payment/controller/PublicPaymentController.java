package com.ticketwar.paymentservice.payment.controller;

import com.ticketwar.paymentservice.config.GatewayIdentityFilter;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentReceiptResponseDto;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PublicPaymentController {
  private final PaymentOperationService paymentOperationService;

  public PublicPaymentController(PaymentOperationService paymentOperationService) {
    this.paymentOperationService = paymentOperationService;
  }

  @GetMapping("/{paymentRequestId}/receipt")
  public ResponseEntity<PublicPaymentReceiptResponseDto> receipt(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String paymentRequestId) {
    return ResponseEntity.ok(paymentOperationService.getReceipt(userId, paymentRequestId));
  }
}
