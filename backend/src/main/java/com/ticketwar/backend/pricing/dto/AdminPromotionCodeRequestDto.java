package com.ticketwar.backend.pricing.dto;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.TicketType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record AdminPromotionCodeRequestDto(
    @NotBlank @Schema(description = "프로모션 코드", example = "OPEN10") String code,
    @NotBlank @Schema(description = "프로모션 이름", example = "오픈 기념 10% 할인") String name,
    @Schema(description = "적용 경기 ID. null이면 전체 경기", example = "1") Long gameId,
    @Schema(description = "적용 예매 채널. null이면 전체 채널", example = "ONLINE")
        BookingChannel bookingChannel,
    @Schema(description = "적용 권종. null이면 전체 권종", example = "ADULT") TicketType ticketType,
    @NotNull @Schema(description = "할인 타입", example = "PERCENT") DiscountType discountType,
    @NotNull @Min(0) @Schema(description = "할인 값", example = "10") Integer discountValue,
    @Schema(description = "사용 시작 시각") OffsetDateTime startsAt,
    @Schema(description = "사용 종료 시각") OffsetDateTime endsAt,
    @Schema(description = "활성 여부", example = "true") Boolean active) {}
