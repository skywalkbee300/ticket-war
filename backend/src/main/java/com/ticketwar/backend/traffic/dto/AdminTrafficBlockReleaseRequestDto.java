package com.ticketwar.backend.traffic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AdminTrafficBlockReleaseRequestDto(
    @NotBlank @Schema(description = "차단 해제 사유", example = "오탐 해제") String reason) {}
