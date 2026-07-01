package com.ticketwar.backend.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminNotificationEmailFailureItemResponseDto(
    @Schema(description = "알림 ID", example = "1") Long notificationId,
    @Schema(description = "사용자 ID", example = "10") Long userId,
    @Schema(description = "알림 유형", example = "PAYMENT_SUCCESS") String type,
    @Schema(description = "제목", example = "결제가 완료되었습니다") String title,
    @Schema(description = "대상 유형", example = "PAYMENT") String targetType,
    @Schema(description = "대상 ID", example = "pay_1") String targetId,
    @Schema(description = "이메일 상태", example = "RETRYING") String emailStatus,
    @Schema(description = "재시도 횟수", example = "2") Integer emailRetryCount,
    @Schema(description = "다음 재시도 시각") OffsetDateTime emailNextAttemptAt,
    @Schema(description = "마지막 시도 시각") OffsetDateTime emailLastAttemptAt,
    @Schema(description = "실패 사유", example = "smtp unavailable") String emailFailureMessage,
    @Schema(description = "알림 생성 시각") OffsetDateTime createdAt) {}
