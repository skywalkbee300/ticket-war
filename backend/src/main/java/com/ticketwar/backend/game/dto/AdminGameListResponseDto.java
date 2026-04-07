package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminGameListResponseDto(
    @Schema(description = "관리자 경기 목록") List<AdminGameResponseDto> games) {}
