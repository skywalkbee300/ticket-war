package com.ticketwar.backend.resale.controller;

import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.service.PaymentService;
import com.ticketwar.backend.resale.dto.ResaleOfferAcceptRequestDto;
import com.ticketwar.backend.resale.dto.ResaleOfferResponseDto;
import com.ticketwar.backend.resale.dto.ResaleWaitlistItemResponseDto;
import com.ticketwar.backend.resale.dto.ResaleWaitlistListResponseDto;
import com.ticketwar.backend.resale.dto.ResaleWaitlistRegisterRequestDto;
import com.ticketwar.backend.resale.service.ResaleService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/resale")
public class ResaleController {

  private final ResaleService resaleService;
  private final PaymentService paymentService;

  public ResaleController(ResaleService resaleService, PaymentService paymentService) {
    this.resaleService = resaleService;
    this.paymentService = paymentService;
  }

  @PostMapping("/waitlist")
  public ResponseEntity<ResaleWaitlistItemResponseDto> registerWaitlist(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody ResaleWaitlistRegisterRequestDto request) {
    return ResponseEntity.ok(resaleService.register(userId, request));
  }

  @GetMapping("/waitlist")
  public ResponseEntity<ResaleWaitlistListResponseDto> getMyWaitlist(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(resaleService.getMyWaitlist(userId));
  }

  @DeleteMapping("/waitlist/{entryId}")
  public ResponseEntity<ResaleWaitlistItemResponseDto> cancelWaitlist(
      @AuthenticationPrincipal Long userId, @PathVariable Long entryId) {
    return ResponseEntity.ok(resaleService.cancelWaitlist(userId, entryId));
  }

  @PostMapping("/offers/{offerId}/decline")
  public ResponseEntity<ResaleOfferResponseDto> declineOffer(
      @AuthenticationPrincipal Long userId, @PathVariable Long offerId) {
    return ResponseEntity.ok(resaleService.declineOffer(userId, offerId));
  }

  @PostMapping("/offers/{offerId}/accept")
  public ResponseEntity<PaymentEntryResponseDto> acceptOffer(
      @AuthenticationPrincipal Long userId,
      @PathVariable Long offerId,
      @Valid @RequestBody ResaleOfferAcceptRequestDto request) {
    return ResponseEntity.ok(
        paymentService.entryFromResaleOffer(userId, offerId, request.idempotencyKey()));
  }
}
