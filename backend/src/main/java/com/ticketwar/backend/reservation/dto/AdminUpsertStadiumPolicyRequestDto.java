package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record AdminUpsertStadiumPolicyRequestDto(
    @NotBlank @Schema(description = "경기장 이름", example = "잠실 야구장") String stadiumName,
    @Min(1) @Schema(description = "경기당 1인 최대 예매 수", example = "2") int maxTicketsPerUserPerGame,
    @Min(1) @Schema(description = "경기 시작 몇 분 전부터 예매 오픈할지", example = "10080")
        long openMinutesBeforeGame,
    @Min(0) @Schema(description = "경기 시작 몇 분 전까지 예매 허용할지", example = "10")
        long closeMinutesBeforeGame,
    @Min(0) @Schema(description = "경기 시작 몇 분 전까지 취소 허용할지", example = "30")
        long cancellationDeadlineMinutesBeforeGame) {}
