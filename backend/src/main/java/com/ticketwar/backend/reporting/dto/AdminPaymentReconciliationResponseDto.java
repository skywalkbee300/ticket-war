package com.ticketwar.backend.reporting.dto;

import java.util.List;

public record AdminPaymentReconciliationResponseDto(
    AdminPaymentReconciliationSummaryDto summary,
    List<AdminPaymentReconciliationItemDto> items,
    String csvContent) {}
