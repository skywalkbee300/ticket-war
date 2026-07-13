package com.ticketwar.paymentservice.payment.dto;

import java.util.List;

public record PublicCheckoutCompleteResponseDto(
    Long gameId,
    String checkoutResult,
    boolean allApplied,
    int appliedCount,
    List<PublicCheckoutResultItemDto> payments) {}
