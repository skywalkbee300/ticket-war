package com.ticketwar.backend.account.dto;

import com.ticketwar.backend.account.entity.LegalDocumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateAgreementRequestDto(
    @Schema(description = "문서 유형", example = "MARKETING_NOTICE") @NotNull(message = "문서 유형은 필수입니다.")
        LegalDocumentType documentType,
    @Schema(description = "동의 여부", example = "true") boolean agreed) {}
