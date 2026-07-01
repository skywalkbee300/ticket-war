package com.ticketwar.backend.reporting.dto;

public record AdminSettlementValidationIssueDto(
    String severity, String code, String message, long count) {}
