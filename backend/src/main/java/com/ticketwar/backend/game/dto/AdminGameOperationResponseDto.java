package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminGameOperationResponseDto(
    @Schema(description = "처리 후 경기 정보") AdminGameResponseDto game,
    @Schema(description = "수행 작업", example = "CANCEL") String operation,
    @Schema(description = "처리 대상 결제 수", example = "3") int targetPaymentCount,
    @Schema(description = "취소 처리된 결제 수", example = "3") int cancelledPaymentCount,
    @Schema(description = "환불 보상 대상 결제 수", example = "2") int refundedPaymentCount,
    @Schema(description = "취소 처리된 티켓 수", example = "2") int ticketCancelledCount,
    @Schema(description = "이미 최종 처리되어 건너뛴 수", example = "0") int skippedPaymentCount) {}
