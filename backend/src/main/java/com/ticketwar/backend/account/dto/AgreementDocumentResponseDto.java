package com.ticketwar.backend.account.dto;

import com.ticketwar.backend.account.entity.LegalDocument;
import com.ticketwar.backend.account.entity.LegalDocumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AgreementDocumentResponseDto(
    @Schema(description = "문서 유형", example = "TERMS_OF_SERVICE") LegalDocumentType documentType,
    @Schema(description = "버전", example = "2026-07-v1") String version,
    @Schema(description = "제목", example = "서비스 이용약관") String title,
    @Schema(description = "요약") String summary,
    @Schema(description = "필수 동의 여부", example = "true") boolean required,
    @Schema(description = "시행 시각") OffsetDateTime effectiveAt,
    @Schema(description = "현재 사용자 동의 여부", example = "true") boolean agreed,
    @Schema(description = "동의 시각") OffsetDateTime agreedAt) {

  public static AgreementDocumentResponseDto of(
      LegalDocument document, boolean agreed, OffsetDateTime agreedAt) {
    return new AgreementDocumentResponseDto(
        document.getDocumentType(),
        document.getVersion(),
        document.getTitle(),
        document.getSummary(),
        document.isRequired(),
        document.getEffectiveAt(),
        agreed,
        agreedAt);
  }
}
