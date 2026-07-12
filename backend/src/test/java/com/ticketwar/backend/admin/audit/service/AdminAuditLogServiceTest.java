package com.ticketwar.backend.admin.audit.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.entity.AdminAuditLog;
import com.ticketwar.backend.admin.audit.repository.AdminAuditLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AdminAuditLogServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  @Mock private AdminAuditLogRepository adminAuditLogRepository;

  @AfterEach
  void tearDown() {
    MDC.clear();
  }

  @Test
  void record_shouldPersistAuditLogWithTraceId() {
    AdminAuditLogService service = new AdminAuditLogService(adminAuditLogRepository, FIXED_CLOCK);
    MDC.put("traceId", "trace-1");

    service.record(
        99L,
        "PAYMENT_ADMIN",
        "ADMIN_PAYMENT_CANCELLED",
        "PAYMENT",
        "pay_1",
        "웹훅 장애 보상",
        "ONLINE",
        "GAME",
        "1");

    ArgumentCaptor<AdminAuditLog> captor = ArgumentCaptor.forClass(AdminAuditLog.class);
    verify(adminAuditLogRepository).save(captor.capture());
    AdminAuditLog saved = captor.getValue();
    assertEquals(99L, saved.getActorId());
    assertEquals("PAYMENT_ADMIN", saved.getActorRole());
    assertEquals("ADMIN_PAYMENT_CANCELLED", saved.getAction());
    assertEquals("PAYMENT", saved.getTargetType());
    assertEquals("pay_1", saved.getTargetId());
    assertEquals("웹훅 장애 보상", saved.getReason());
    assertEquals("trace-1", saved.getTraceId());
    assertEquals("ONLINE", saved.getChannel());
    assertEquals("GAME", saved.getScopeType());
    assertEquals("1", saved.getScopeId());
    assertEquals(OffsetDateTime.now(FIXED_CLOCK), saved.getCreatedAt());
  }

  @Test
  void search_shouldMapPageToResponse() {
    AdminAuditLogService service = new AdminAuditLogService(adminAuditLogRepository, FIXED_CLOCK);
    AdminAuditLog log =
        new AdminAuditLog(
            99L,
            "OPS_ADMIN",
            "ADMIN_RESERVATION_FORCE_RELEASE",
            "RESERVATION",
            "1001",
            "좌석 복구",
            "trace-2",
            "ONLINE",
            "GAME",
            "10",
            OffsetDateTime.parse("2026-06-01T12:00:00+09:00"));
    ReflectionTestUtils.setField(log, "id", 7L);

    when(adminAuditLogRepository.searchWithKeyword(
            any(),
            any(),
            eq("ADMIN_RESERVATION_FORCE_RELEASE"),
            eq("trace-2"),
            any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(log)));

    var response =
        service.search(
            OffsetDateTime.parse("2026-06-01T00:00:00+09:00"),
            OffsetDateTime.parse("2026-06-02T00:00:00+09:00"),
            "ADMIN_RESERVATION_FORCE_RELEASE",
            "trace-2",
            0,
            20);

    assertEquals(1, response.logs().size());
    assertEquals("OPS_ADMIN#99", response.logs().get(0).actor());
    assertEquals("RESERVATION:1001", response.logs().get(0).target());
    assertEquals("ONLINE", response.logs().get(0).channel());
    assertEquals("GAME", response.logs().get(0).scopeType());
    assertEquals("10", response.logs().get(0).scopeId());
    assertEquals("trace-2", response.logs().get(0).traceId());
  }

  @Test
  void search_shouldUseQueryWithoutKeywordWhenKeywordBlank() {
    AdminAuditLogService service = new AdminAuditLogService(adminAuditLogRepository, FIXED_CLOCK);
    when(adminAuditLogRepository.searchWithoutKeyword(
            eq(OffsetDateTime.parse("1970-01-01T00:00:00Z")),
            eq(OffsetDateTime.now(FIXED_CLOCK).plusYears(100)),
            eq("ADMIN_PAYMENT_CANCELLED"),
            any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of()));

    service.search(null, null, "ADMIN_PAYMENT_CANCELLED", "  ", 0, 20);

    verify(adminAuditLogRepository)
        .searchWithoutKeyword(
            eq(OffsetDateTime.parse("1970-01-01T00:00:00Z")),
            eq(OffsetDateTime.now(FIXED_CLOCK).plusYears(100)),
            eq("ADMIN_PAYMENT_CANCELLED"),
            any(Pageable.class));
  }
}
