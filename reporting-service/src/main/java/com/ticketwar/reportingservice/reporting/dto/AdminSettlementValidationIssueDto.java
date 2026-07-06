package com.ticketwar.reportingservice.reporting.dto;

public record AdminSettlementValidationIssueDto(
    String severity, String code, String message, long count) {}
