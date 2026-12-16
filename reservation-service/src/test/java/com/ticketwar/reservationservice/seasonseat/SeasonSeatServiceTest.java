package com.ticketwar.reservationservice.seasonseat;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;

class SeasonSeatServiceTest {
  private JdbcTemplate jdbc;
  private SeasonSeatService service;
  private TransactionTemplate tx;
  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-06-01T00:00:00Z");

  @BeforeEach
  void setup() throws Exception {
    var ds =
        new SingleConnectionDataSource(
            "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
            "sa",
            "",
            true);
    jdbc = new JdbcTemplate(ds);
    jdbc.execute(
        "CREATE TABLE reservation_seat_catalog(seat_id BIGINT PRIMARY KEY,game_id BIGINT,status VARCHAR(30),price INTEGER,updated_at TIMESTAMP WITH TIME ZONE)");
    jdbc.execute(
        "CREATE TABLE reservation_seat_inventory(seat_id BIGINT PRIMARY KEY,status VARCHAR(30),updated_at TIMESTAMP WITH TIME ZONE)");
    jdbc.execute(
        "CREATE TABLE reservations(seat_id BIGINT,status VARCHAR(30),hold_expires_at TIMESTAMP WITH TIME ZONE)");
    var resource =
        new org.springframework.core.io.ClassPathResource(
            "db/migration/V6__add_season_seat_ownership.sql");
    var sql =
        new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
            .replace("TIMESTAMPTZ", "TIMESTAMP WITH TIME ZONE");
    for (var statement : sql.split(";")) if (!statement.isBlank()) jdbc.execute(statement);
    service =
        new SeasonSeatService(
            new NamedParameterJdbcTemplate(ds), Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
    tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    seed(1, "LG 트윈스", 2026);
    seed(2, "LG 트윈스", 2026);
    seed(3, "두산 베어스", 2026);
    seed(4, "LG 트윈스", 2027);
    var displayMigration =
        new org.springframework.core.io.ClassPathResource(
            "db/migration/V7__add_ticket_display_snapshot.sql");
    for (var statement :
        new String(displayMigration.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
            .replaceAll(",\\s*ADD COLUMN", ";ALTER TABLE reservation_seat_identity ADD COLUMN")
            .split(";")) {
      if (!statement.isBlank()) jdbc.execute(statement);
    }
  }

  @Test
  void localCatalogProvidesTheFullTicketDisplaySnapshot() {
    jdbc.update(
        "UPDATE reservation_seat_identity SET starts_at=?, away_team='DOOSAN',seat_number=8 WHERE seat_id=1",
        NOW);
    var store =
        new com.ticketwar.reservationservice.reservation.repository.JdbcReservationCommandStore(
            new NamedParameterJdbcTemplate(jdbc));
    var snapshot = store.findTicketDisplaySnapshot(1L);
    assertThat(snapshot)
        .containsEntry("awayTeam", "DOOSAN")
        .containsEntry("section", "101")
        .containsEntry("seatNumber", 8);
    assertThat(OffsetDateTime.parse((String) snapshot.get("startsAt"))).isEqualTo(NOW);
  }

  private void seed(long id, String team, int year) {
    jdbc.update(
        "INSERT INTO reservation_seat_catalog VALUES (?,?,'AVAILABLE',12000,?)", id, id, NOW);
    jdbc.update(
        "INSERT INTO reservation_seat_identity (seat_id,game_id,home_team,season_year,starts_at,stadium_name,section,row_label,seat_number,source_status) VALUES (?,?,?,?,?,?,?,?,?,?)",
        id,
        id,
        team,
        year,
        NOW.plusDays(id),
        "잠실 야구장",
        "101",
        "A",
        1,
        "AVAILABLE");
  }

  private SeasonSeatService.FixedSeat claim(long subscription, long user) {
    return new SeasonSeatService.FixedSeat(
        subscription, user, "LG 트윈스", 2026, "잠실 야구장", "101", "A", 1);
  }

  @Test
  void blocksAllHomeGamesIncludingNewGamesButNotAwayOrNextSeason() {
    tx.executeWithoutResult(
        s -> {
          var claim = service.assign(claim(10, 100));
          assertThat(service.assign(claim)).isEqualTo(claim);
          assertThatThrownBy(() -> service.assertOrdinaryHoldAllowed(List.of(1L)))
              .hasMessageContaining("시즌권 전용");
          assertThatThrownBy(() -> service.assertOrdinaryHoldAllowed(List.of(2L)))
              .hasMessageContaining("시즌권 전용");
          service.assertOrdinaryHoldAllowed(List.of(3L, 4L));
          seed(5, "LG 트윈스", 2026);
          assertThatThrownBy(() -> service.assertOrdinaryHoldAllowed(List.of(5L)))
              .hasMessageContaining("시즌권 전용");
          assertThatThrownBy(() -> service.assign(claim(11, 101))).hasMessageContaining("다른 시즌권");
        });
  }

  @Test
  void anyExistingReservationPreventsAllocationWithoutPartialEffects() {
    tx.executeWithoutResult(
        s -> {
          jdbc.update(
              "INSERT INTO reservations VALUES (2,'PAYMENT_PENDING',?)", NOW.plusMinutes(5));
          assertThatThrownBy(() -> service.assign(claim(10, 100))).hasMessageContaining("이미 예매");
          assertThat(
                  jdbc.queryForObject("SELECT count(*) FROM reservation_season_seats", Long.class))
              .isZero();
          jdbc.update("UPDATE reservations SET status='CONFIRMED'");
          assertThatThrownBy(() -> service.assign(claim(10, 100))).hasMessageContaining("이미 예매");
        });
  }

  @Test
  void missingIdentityFailsClosedAndSeatChangesAreNotSilent() {
    tx.executeWithoutResult(
        s -> {
          assertThatThrownBy(() -> service.assertOrdinaryHoldAllowed(List.of(999L)))
              .hasMessageContaining("다시 확인");
          service.assign(claim(10, 100));
          assertThatThrownBy(
                  () ->
                      service.assign(
                          new SeasonSeatService.FixedSeat(
                              10L, 100L, "LG 트윈스", 2026, "잠실 야구장", "101", "A", 2)))
              .hasMessageContaining("이미 고정 좌석");
          assertThat(service.find(10L, 101L)).isNull();
        });
  }

  @Test
  void primaryCatalogBookingsAlsoBlockAllocation() {
    tx.executeWithoutResult(
        s -> {
          jdbc.update(
              "UPDATE reservation_seat_identity SET source_status='BOOKED' WHERE seat_id=2");
          assertThatThrownBy(() -> service.assign(claim(10, 100))).hasMessageContaining("이미 예매");
        });
  }
}
