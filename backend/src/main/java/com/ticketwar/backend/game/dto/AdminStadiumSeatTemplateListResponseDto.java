package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminStadiumSeatTemplateListResponseDto(
    @Schema(description = "경기장 좌석 템플릿 목록") List<AdminStadiumSeatTemplateResponseDto> templates) {}
