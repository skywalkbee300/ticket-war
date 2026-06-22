package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminGameCancelRequestDto(
    @NotBlank @Size(max = 500) @Schema(description = "취소 사유", example = "우천 취소") String reason) {}
