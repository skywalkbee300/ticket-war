package com.ticketwar.backend.payment.controller;

import com.ticketwar.backend.payment.docs.PaymentApiDocs;
import com.ticketwar.backend.payment.dto.PaymentEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentFailRequestDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController implements PaymentApiDocs {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/entry")
    @Override
    public ResponseEntity<PaymentEntryResponseDto> entry(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody PaymentEntryRequestDto request
    ) {
        return ResponseEntity.ok(paymentService.entry(userId, request));
    }

    @PostMapping("/{paymentRequestId}/success")
    @Override
    public ResponseEntity<PaymentResultResponseDto> success(
            @AuthenticationPrincipal Long userId,
            @PathVariable String paymentRequestId
    ) {
        return ResponseEntity.ok(paymentService.success(userId, paymentRequestId));
    }

    @PostMapping("/{paymentRequestId}/fail")
    @Override
    public ResponseEntity<PaymentResultResponseDto> fail(
            @AuthenticationPrincipal Long userId,
            @PathVariable String paymentRequestId,
            @RequestBody(required = false) PaymentFailRequestDto request
    ) {
        String reason = request == null ? null : request.reason();
        return ResponseEntity.ok(paymentService.fail(userId, paymentRequestId, reason));
    }
}
