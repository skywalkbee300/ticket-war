package com.ticketwar.backend.bookingops.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AdminCsvJobResponseDto(
    Long jobId,
    String jobType,
    String fileName,
    String status,
    int totalRows,
    int validRows,
    int invalidRows,
    List<String> headers,
    List<AdminCsvRowPreviewDto> previewRows,
    String failureReport,
    int appliedRows,
    String applyReport,
    OffsetDateTime appliedAt,
    OffsetDateTime createdAt) {}
