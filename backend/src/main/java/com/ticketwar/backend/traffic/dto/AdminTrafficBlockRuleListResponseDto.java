package com.ticketwar.backend.traffic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminTrafficBlockRuleListResponseDto(
    @Schema(description = "차단 목록") List<AdminTrafficBlockRuleResponseDto> blocks) {}
