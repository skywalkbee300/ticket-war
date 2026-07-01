package com.ticketwar.backend.reporting.dto;

import jakarta.validation.constraints.Size;

public record AdminSettlementActionRequestDto(@Size(max = 500) String reason) {}
