package com.ticketwar.reportingservice.reporting.dto;

public record AdminPaymentReconciliationSummaryDto(
    int matchedCount,
    int missingInternalCount,
    int missingProviderCount,
    int amountMismatchCount,
    int statusMismatchCount,
    int duplicateProviderCount,
    int transactionIdMismatchCount,
    int paymentMethodMismatchCount,
    int totalIssueCount) {}
