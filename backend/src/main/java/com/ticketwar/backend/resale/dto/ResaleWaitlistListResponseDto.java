package com.ticketwar.backend.resale.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ResaleWaitlistListResponseDto(
    @Schema(description = "취소표 대기 목록") List<ResaleWaitlistItemResponseDto> entries) {}
