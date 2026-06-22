package com.ticketwar.backend.admin.audit.dto;

import java.util.List;

public record AdminAuditLogListResponseDto(
    List<AdminAuditLogItemResponseDto> logs,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
