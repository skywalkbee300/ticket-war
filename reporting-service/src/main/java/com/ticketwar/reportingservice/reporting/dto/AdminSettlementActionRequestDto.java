package com.ticketwar.reportingservice.reporting.dto;

import jakarta.validation.constraints.Size;

public record AdminSettlementActionRequestDto(@Size(max = 500) String reason) {}
