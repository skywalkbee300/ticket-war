package com.ticketwar.backend.game.dto;

import com.ticketwar.backend.game.entity.SeatGrade;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminSeatUpsertItemRequestDto(
    @Schema(description = "좌석 ID(수정 시 사용)", example = "1001") Long seatId,
    @NotBlank @Size(max = 30) @Schema(description = "구역", example = "1루") String section,
    @NotBlank @Size(max = 20) @Schema(description = "열", example = "A") String rowLabel,
    @NotNull @Min(1) @Schema(description = "좌석 번호", example = "12") Integer seatNumber,
    @NotNull @Schema(description = "좌석 등급", example = "R") SeatGrade grade,
    @NotNull @Min(1) @Schema(description = "좌석 가격", example = "120000") Integer price) {}
