package com.ticketwar.backend.integration.reportingservice;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.integration.reportingservice.outbox.ReportingProjectionOutbox;
import com.ticketwar.backend.integration.reportingservice.outbox.ReportingProjectionOutboxRepository;
import com.ticketwar.backend.integration.reportingservice.outbox.ReportingProjectionType;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.repository.StadiumReservationPolicyRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportingProjectionSyncService {

  private static final int SEAT_SYNC_BATCH_SIZE = 500;

  private final ExternalReportingServiceProperties properties;
  private final ReportingProjectionOutboxRepository outboxRepository;
  private final StadiumReservationPolicyRepository stadiumReservationPolicyRepository;
  private final ReservationProperties reservationProperties;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public ReportingProjectionSyncService(
      ExternalReportingServiceProperties properties,
      ReportingProjectionOutboxRepository outboxRepository,
      StadiumReservationPolicyRepository stadiumReservationPolicyRepository,
      ReservationProperties reservationProperties,
      Clock clock) {
    this.properties = properties;
    this.outboxRepository = outboxRepository;
    this.stadiumReservationPolicyRepository = stadiumReservationPolicyRepository;
    this.reservationProperties = reservationProperties;
    this.clock = clock;
  }

  @Transactional
  public void syncGameAfterCommit(Game game) {
    if (!properties.isProjectionSyncEnabled()) {
      return;
    }
    OffsetDateTime now = now();
    long[] bookingWindow = bookingWindow(game);
    enqueue(
        ReportingProjectionType.GAME,
        "game:" + game.getId(),
        new ExternalReportingGameProjectionRequest(
            game.getId(),
            game.getHomeTeam(),
            game.getAwayTeam(),
            game.getStadiumName(),
            game.getStartsAt(),
            game.getStatus().name(),
            bookingWindow[0],
            bookingWindow[1],
            now),
        now);
  }

  @Transactional
  public void syncSeatsAfterCommit(List<Seat> seats) {
    if (!properties.isProjectionSyncEnabled() || seats == null || seats.isEmpty()) {
      return;
    }
    OffsetDateTime now = now();
    List<ExternalReportingSeatProjectionItem> snapshots =
        seats.stream()
            .map(
                seat ->
                    new ExternalReportingSeatProjectionItem(
                        seat.getId(),
                        seat.getGame().getId(),
                        seat.getGrade().name(),
                        seat.getStatus().name(),
                        now))
            .toList();
    for (int offset = 0; offset < snapshots.size(); offset += SEAT_SYNC_BATCH_SIZE) {
      int end = Math.min(offset + SEAT_SYNC_BATCH_SIZE, snapshots.size());
      List<ExternalReportingSeatProjectionItem> batch =
          new ArrayList<>(snapshots.subList(offset, end));
      enqueue(
          ReportingProjectionType.SEATS,
          "seats:" + batch.getFirst().seatId() + ":" + batch.getLast().seatId(),
          new ExternalReportingSeatProjectionRequest(batch),
          now);
    }
  }

  @Transactional
  public void syncOperational(
      String source, long failureCount, long pendingCount, OffsetDateTime updatedAt) {
    if (!properties.isProjectionSyncEnabled()) {
      return;
    }
    OffsetDateTime snapshotAt = updatedAt == null ? now() : updatedAt;
    enqueue(
        ReportingProjectionType.OPERATIONAL,
        "operational:" + source,
        new ExternalReportingOperationalProjectionRequest(
            source, Math.max(0, failureCount), Math.max(0, pendingCount), snapshotAt),
        snapshotAt);
  }

  private void enqueue(
      ReportingProjectionType type, String aggregateKey, Object payload, OffsetDateTime createdAt) {
    outboxRepository.save(
        new ReportingProjectionOutbox(type, aggregateKey, toJson(payload), createdAt));
  }

  private String toJson(Object payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException exception) {
      throw new IllegalArgumentException(
          "Reporting projection payload cannot be serialized.", exception);
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }

  private long[] bookingWindow(Game game) {
    return stadiumReservationPolicyRepository
        .findByStadiumNameIgnoreCase(game.getStadiumName())
        .map(
            policy ->
                new long[] {policy.getOpenMinutesBeforeGame(), policy.getCloseMinutesBeforeGame()})
        .orElseGet(
            () ->
                new long[] {
                  reservationProperties.getOpenMinutesBeforeGame(),
                  reservationProperties.getCloseMinutesBeforeGame()
                });
  }
}
