package com.ticketwar.backend.resale.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ResaleOfferAcceptRequestDto(
    @NotBlank @Schema(description = "멱등성 키", example = "resale-offer-10-user-1")
        String idempotencyKey) {}
