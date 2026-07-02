package com.ticketwar.backend.ticket.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.ErrorCode;
import com.ticketwar.backend.ticket.dto.AdminTicketCheckInAdminStatDto;
import com.ticketwar.backend.ticket.dto.AdminTicketCheckInFailureItemDto;
import com.ticketwar.backend.ticket.dto.AdminTicketCheckInGateStatDto;
import com.ticketwar.backend.ticket.dto.AdminTicketCheckInStatsResponseDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.entity.TicketCheckInEvent;
import com.ticketwar.backend.ticket.entity.TicketCheckInResult;
import com.ticketwar.backend.ticket.repository.TicketCheckInEventRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketCheckInEventService {

  private static final int RECENT_FAILURE_LIMIT = 50;

  private final TicketCheckInEventRepository ticketCheckInEventRepository;
  private final Clock clock;

  public TicketCheckInEventService(
      TicketCheckInEventRepository ticketCheckInEventRepository, Clock clock) {
    this.ticketCheckInEventRepository = ticketCheckInEventRepository;
    this.clock = clock;
  }

  @Transactional
  public void recordSuccess(Long adminId, TicketVerifyResponseDto response) {
    ticketCheckInEventRepository.save(
        TicketCheckInEvent.create(
            response.ticketNumber(),
            response.gameId(),
            response.seatId(),
            response.gate(),
            adminId,
            TicketCheckInResult.SUCCESS,
            null,
            "검표 성공",
            now()));
  }

  @Transactional
  public void recordFailure(Long adminId, String gate, Exception exception) {
    String code = resolveErrorCode(exception);
    TicketCheckInResult result =
        "TICKET_ALREADY_CHECKED_IN".equals(code)
            ? TicketCheckInResult.DUPLICATE
            : TicketCheckInResult.FAILURE;
    ticketCheckInEventRepository.save(
        TicketCheckInEvent.create(
            null, null, null, gate, adminId, result, code, exception.getMessage(), now()));
  }

  @Transactional(readOnly = true)
  public AdminTicketCheckInStatsResponseDto getStats(OffsetDateTime from, OffsetDateTime to) {
    OffsetDateTime safeTo = to == null ? now() : to;
    OffsetDateTime safeFrom = from == null ? safeTo.minusHours(24) : from;
    List<TicketCheckInEvent> events =
        ticketCheckInEventRepository.findByCheckedAtBetweenOrderByCheckedAtDescIdDesc(
            safeFrom, safeTo);
    List<TicketCheckInEvent> recentFailures =
        ticketCheckInEventRepository.findByResultOrderByCheckedAtDescIdDesc(
            TicketCheckInResult.FAILURE, PageRequest.of(0, RECENT_FAILURE_LIMIT));

    long successCount = countByResult(events, TicketCheckInResult.SUCCESS);
    long failureCount = countByResult(events, TicketCheckInResult.FAILURE);
    long duplicateCount = countByResult(events, TicketCheckInResult.DUPLICATE);

    return new AdminTicketCheckInStatsResponseDto(
        safeFrom,
        safeTo,
        events.size(),
        successCount,
        failureCount,
        duplicateCount,
        toGateStats(events),
        toAdminStats(events),
        recentFailures.stream().map(this::toFailureItem).toList());
  }

  private List<AdminTicketCheckInGateStatDto> toGateStats(List<TicketCheckInEvent> events) {
    Map<String, List<TicketCheckInEvent>> grouped = new LinkedHashMap<>();
    for (TicketCheckInEvent event : events) {
      grouped
          .computeIfAbsent(normalizeGate(event.getGate()), ignored -> new ArrayList<>())
          .add(event);
    }
    return grouped.entrySet().stream()
        .map(
            entry ->
                new AdminTicketCheckInGateStatDto(
                    entry.getKey(),
                    entry.getValue().size(),
                    countByResult(entry.getValue(), TicketCheckInResult.SUCCESS),
                    countByResult(entry.getValue(), TicketCheckInResult.FAILURE),
                    countByResult(entry.getValue(), TicketCheckInResult.DUPLICATE)))
        .sorted(Comparator.comparing(AdminTicketCheckInGateStatDto::gate))
        .toList();
  }

  private List<AdminTicketCheckInAdminStatDto> toAdminStats(List<TicketCheckInEvent> events) {
    Map<Long, List<TicketCheckInEvent>> grouped = new LinkedHashMap<>();
    for (TicketCheckInEvent event : events) {
      grouped.computeIfAbsent(event.getAdminId(), ignored -> new ArrayList<>()).add(event);
    }
    return grouped.entrySet().stream()
        .map(
            entry ->
                new AdminTicketCheckInAdminStatDto(
                    entry.getKey(),
                    entry.getValue().size(),
                    countByResult(entry.getValue(), TicketCheckInResult.SUCCESS),
                    countByResult(entry.getValue(), TicketCheckInResult.FAILURE)))
        .sorted(Comparator.comparing(AdminTicketCheckInAdminStatDto::totalCount).reversed())
        .toList();
  }

  private AdminTicketCheckInFailureItemDto toFailureItem(TicketCheckInEvent event) {
    return new AdminTicketCheckInFailureItemDto(
        event.getId(),
        event.getTicketNumber(),
        event.getGate(),
        event.getAdminId(),
        event.getFailureCode(),
        event.getMessage(),
        event.getCheckedAt());
  }

  private long countByResult(List<TicketCheckInEvent> events, TicketCheckInResult result) {
    return events.stream().filter(event -> event.getResult() == result).count();
  }

  private String resolveErrorCode(Exception exception) {
    if (exception instanceof BusinessException businessException) {
      ErrorCode errorCode = businessException.getErrorCode();
      return errorCode == null ? "BUSINESS_ERROR" : errorCode.getCode();
    }
    if (exception instanceof IllegalStateException) {
      return "CHECK_IN_STATE_ERROR";
    }
    return exception.getClass().getSimpleName();
  }

  private String normalizeGate(String gate) {
    return gate == null || gate.isBlank() ? "UNKNOWN" : gate.trim();
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
