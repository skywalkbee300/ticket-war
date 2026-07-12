package com.ticketwar.backend.admin.audit.service;

import com.ticketwar.backend.admin.audit.dto.AdminAuditLogItemResponseDto;
import com.ticketwar.backend.admin.audit.dto.AdminAuditLogListResponseDto;
import com.ticketwar.backend.admin.audit.entity.AdminAuditLog;
import com.ticketwar.backend.admin.audit.repository.AdminAuditLogRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuditLogService {

  private static final int MAX_PAGE_SIZE = 100;
  private static final OffsetDateTime SEARCH_BEGIN = OffsetDateTime.parse("1970-01-01T00:00:00Z");

  private final AdminAuditLogRepository adminAuditLogRepository;
  private final Clock clock;

  public AdminAuditLogService(AdminAuditLogRepository adminAuditLogRepository, Clock clock) {
    this.adminAuditLogRepository = adminAuditLogRepository;
    this.clock = clock;
  }

  @Transactional
  public void record(
      Long actorId,
      String actorRole,
      String action,
      String targetType,
      String targetId,
      String reason) {
    record(actorId, actorRole, action, targetType, targetId, reason, null, null, null);
  }

  @Transactional
  public void record(
      Long actorId,
      String actorRole,
      String action,
      String targetType,
      String targetId,
      String reason,
      String channel,
      String scopeType,
      String scopeId) {
    adminAuditLogRepository.save(
        new AdminAuditLog(
            actorId,
            normalizeRequired(actorRole, "UNKNOWN_ADMIN"),
            normalizeRequired(action, "UNKNOWN_ACTION"),
            normalizeRequired(targetType, "UNKNOWN_TARGET"),
            normalizeRequired(targetId, "UNKNOWN"),
            normalizeOptional(reason),
            normalizeOptional(MDC.get("traceId")),
            normalizeOptional(channel),
            normalizeOptional(scopeType),
            normalizeOptional(scopeId),
            OffsetDateTime.now(clock)));
  }

  @Transactional(readOnly = true)
  public AdminAuditLogListResponseDto search(
      OffsetDateTime from, OffsetDateTime to, String action, String keyword, int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
    var pageable =
        PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    OffsetDateTime safeFrom = from == null ? SEARCH_BEGIN : from;
    OffsetDateTime safeTo = to == null ? OffsetDateTime.now(clock).plusYears(100) : to;
    String normalizedAction = normalizeFilter(action);
    String safeAction = normalizedAction == null ? "" : normalizedAction;
    String normalizedKeyword = normalizeFilter(keyword);
    var result =
        normalizedKeyword == null
            ? adminAuditLogRepository.searchWithoutKeyword(safeFrom, safeTo, safeAction, pageable)
            : adminAuditLogRepository.searchWithKeyword(
                safeFrom, safeTo, safeAction, normalizedKeyword, pageable);
    return new AdminAuditLogListResponseDto(
        result.getContent().stream().map(this::toItem).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  private AdminAuditLogItemResponseDto toItem(AdminAuditLog log) {
    return new AdminAuditLogItemResponseDto(
        log.getId(),
        log.getActorRole() + "#" + (log.getActorId() == null ? "-" : log.getActorId()),
        log.getAction(),
        log.getTargetType() + ":" + log.getTargetId(),
        log.getChannel(),
        log.getScopeType(),
        log.getScopeId(),
        log.getReason(),
        log.getTraceId(),
        log.getCreatedAt());
  }

  private static String normalizeRequired(String value, String fallback) {
    String normalized = normalizeOptional(value);
    return normalized == null ? fallback : normalized;
  }

  private static String normalizeOptional(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private static String normalizeFilter(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
