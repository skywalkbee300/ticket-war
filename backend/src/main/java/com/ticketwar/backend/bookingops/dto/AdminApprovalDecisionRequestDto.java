package com.ticketwar.backend.bookingops.dto;

import jakarta.validation.constraints.Size;

public record AdminApprovalDecisionRequestDto(@Size(max = 500) String reason) {}
