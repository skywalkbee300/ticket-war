package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PublicCheckoutPrepareResponseDto(
    String checkoutToken,
    OffsetDateTime expiresAt,
    String provider,
    String checkoutUrl,
    String callbackUrl,
    int paymentRequestCount,
    int totalAmount) {}
