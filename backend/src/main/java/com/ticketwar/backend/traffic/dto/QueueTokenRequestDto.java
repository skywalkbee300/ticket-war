package com.ticketwar.backend.traffic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record QueueTokenRequestDto(
    @NotNull @Schema(description = "경기 ID", example = "1") Long gameId) {}
