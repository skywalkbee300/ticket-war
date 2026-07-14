package com.ticketwar.ticketservice.ticket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PublicTicketGiftRequestDto(
    @NotBlank @Email @Size(max = 120) String recipientEmail, @Size(max = 255) String message) {}
