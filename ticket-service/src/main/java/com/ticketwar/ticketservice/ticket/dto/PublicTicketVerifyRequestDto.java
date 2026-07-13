package com.ticketwar.ticketservice.ticket.dto;

import jakarta.validation.constraints.NotBlank;

public record PublicTicketVerifyRequestDto(@NotBlank String qrToken, String gate) {}
