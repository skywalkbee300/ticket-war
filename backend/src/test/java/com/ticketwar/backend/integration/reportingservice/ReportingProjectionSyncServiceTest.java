package com.ticketwar.backend.integration.reportingservice;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.integration.reportingservice.outbox.ReportingProjectionOutbox;
import com.ticketwar.backend.integration.reportingservice.outbox.ReportingProjectionOutboxRepository;
import com.ticketwar.backend.integration.reportingservice.outbox.ReportingProjectionType;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.entity.StadiumReservationPolicy;
import com.ticketwar.backend.reservation.repository.StadiumReservationPolicyRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportingProjectionSyncServiceTest {

  @Mock private ReportingProjectionOutboxRepository outboxRepository;
  @Mock private StadiumReservationPolicyRepository stadiumReservationPolicyRepository;

  private ExternalReportingServiceProperties properties;
  private ReportingProjectionSyncService service;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    properties = new ExternalReportingServiceProperties();
    properties.setProjectionSyncEnabled(true);
    objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    service =
        new ReportingProjectionSyncService(
            properties,
            outboxRepository,
            stadiumReservationPolicyRepository,
            new ReservationProperties(),
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void syncGameAfterCommit_shouldPersistDurableOutboxInsteadOfCallingRemoteService()
      throws Exception {
    service.syncGameAfterCommit(game(10L));

    ArgumentCaptor<ReportingProjectionOutbox> item =
        ArgumentCaptor.forClass(ReportingProjectionOutbox.class);
    verify(outboxRepository).save(item.capture());
    assertEquals(ReportingProjectionType.GAME, item.getValue().getProjectionType());
    ExternalReportingGameProjectionRequest request =
        objectMapper.readValue(
            item.getValue().getPayloadJson(), ExternalReportingGameProjectionRequest.class);
    assertEquals(10L, request.gameId());
    assertEquals("SCHEDULED", request.status());
    assertEquals(10080L, request.openMinutesBeforeGame());
    assertEquals(10L, request.closeMinutesBeforeGame());
  }

  @Test
  void syncGameAfterCommit_shouldSkipWhenProjectionSyncIsDisabled() {
    properties.setProjectionSyncEnabled(false);

    service.syncGameAfterCommit(game(10L));

    verifyNoInteractions(outboxRepository);
  }

  @Test
  void syncGameAfterCommit_shouldUseStadiumReservationPolicy() throws Exception {
    Game game = game(10L);
    when(stadiumReservationPolicyRepository.findByStadiumNameIgnoreCase(game.getStadiumName()))
        .thenReturn(
            Optional.of(
                StadiumReservationPolicy.create(game.getStadiumName(), 4, 20160, 20, 30, 1L)));

    service.syncGameAfterCommit(game);

    ArgumentCaptor<ReportingProjectionOutbox> item =
        ArgumentCaptor.forClass(ReportingProjectionOutbox.class);
    verify(outboxRepository).save(item.capture());
    ExternalReportingGameProjectionRequest request =
        objectMapper.readValue(
            item.getValue().getPayloadJson(), ExternalReportingGameProjectionRequest.class);
    assertEquals(20160L, request.openMinutesBeforeGame());
    assertEquals(20L, request.closeMinutesBeforeGame());
  }

  @Test
  void syncSeatsAfterCommit_shouldSplitLargeSeatListIntoDurableBatches() throws Exception {
    Game game = game(10L);
    List<Seat> seats =
        IntStream.rangeClosed(1, 501)
            .mapToObj(number -> seat((long) number, game, SeatStatus.AVAILABLE))
            .toList();

    service.syncSeatsAfterCommit(seats);

    ArgumentCaptor<ReportingProjectionOutbox> items =
        ArgumentCaptor.forClass(ReportingProjectionOutbox.class);
    verify(outboxRepository, times(2)).save(items.capture());
    ExternalReportingSeatProjectionRequest first =
        objectMapper.readValue(
            items.getAllValues().get(0).getPayloadJson(),
            ExternalReportingSeatProjectionRequest.class);
    ExternalReportingSeatProjectionRequest second =
        objectMapper.readValue(
            items.getAllValues().get(1).getPayloadJson(),
            ExternalReportingSeatProjectionRequest.class);
    assertEquals(500, first.seats().size());
    assertEquals(1, second.seats().size());
  }
}
