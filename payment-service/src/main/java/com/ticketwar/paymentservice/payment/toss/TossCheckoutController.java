package com.ticketwar.paymentservice.payment.toss;

import com.ticketwar.paymentservice.config.GatewayIdentityFilter;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutCompleteResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchActionRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchResultResponseDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments/checkout/toss")
public class TossCheckoutController {
  private final TossCheckoutService service;

  public TossCheckoutController(TossCheckoutService service) {
    this.service = service;
  }

  @PostMapping("/context")
  public TossCheckoutService.Context context(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @RequestBody ContextRequest request) {
    return service.context(userId, request.checkoutToken());
  }

  @PostMapping("/confirm")
  public PublicCheckoutCompleteResponseDto confirm(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @Valid @RequestBody TossCheckoutService.ConfirmRequest request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    return service.confirm(userId, request, traceId);
  }

  @PostMapping("/cancel")
  public PublicPaymentBatchResultResponseDto cancel(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @Valid @RequestBody PublicPaymentBatchActionRequestDto request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    return service.cancel(userId, request.paymentRequestIds(), request.reason(), traceId);
  }

  public record ContextRequest(String checkoutToken) {}
}
