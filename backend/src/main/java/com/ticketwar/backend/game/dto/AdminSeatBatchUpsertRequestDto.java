package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record AdminSeatBatchUpsertRequestDto(
    @NotEmpty @Schema(description = "등록/수정할 좌석 목록")
        List<@Valid AdminSeatUpsertItemRequestDto> seats) {}
