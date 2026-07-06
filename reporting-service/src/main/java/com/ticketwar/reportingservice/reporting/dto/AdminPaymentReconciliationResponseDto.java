package com.ticketwar.reportingservice.reporting.dto;

import java.util.List;

public record AdminPaymentReconciliationResponseDto(
    AdminPaymentReconciliationSummaryDto summary,
    List<AdminPaymentReconciliationItemDto> items,
    String csvContent) {}
