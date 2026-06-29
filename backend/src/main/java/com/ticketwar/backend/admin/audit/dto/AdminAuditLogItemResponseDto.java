package com.ticketwar.backend.admin.audit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminAuditLogItemResponseDto(
    @Schema(description = "감사로그 ID", example = "1") Long id,
    @Schema(description = "수행자", example = "OPS_ADMIN#99") String actor,
    @Schema(description = "조치 유형", example = "ADMIN_PAYMENT_CANCELLED") String action,
    @Schema(description = "대상", example = "PAYMENT:pay_abc") String target,
    @Schema(description = "예매 채널", example = "ONLINE", nullable = true) String channel,
    @Schema(description = "권한/운영 범위 유형", example = "GAME", nullable = true) String scopeType,
    @Schema(description = "권한/운영 범위 ID", example = "1", nullable = true) String scopeId,
    @Schema(description = "운영자 입력 사유", example = "웹훅 장애로 인한 수동 보상") String reason,
    @Schema(description = "요청 추적 ID", example = "9f8d7c6b5a4e3210") String traceId,
    @Schema(description = "생성 시각") OffsetDateTime createdAt) {}
