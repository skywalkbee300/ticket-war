package com.ticketwar.reservationservice.seasonseat;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SeasonSeatService {
  private final NamedParameterJdbcTemplate jdbc;
  private final Clock clock;

  public SeasonSeatService(NamedParameterJdbcTemplate jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  public record Identity(
      Long seatId,
      Long gameId,
      String homeTeam,
      int seasonYear,
      OffsetDateTime startsAt,
      String stadiumName,
      String section,
      String rowLabel,
      int seatNumber,
      int price,
      String status,
      String awayTeam,
      String gameStatus,
      String gameStatusReason) {}

  public record FixedSeat(
      Long subscriptionId,
      Long userId,
      String homeTeam,
      int seasonYear,
      String stadiumName,
      String section,
      String rowLabel,
      int seatNumber) {}

  public record Owner(Long seatId, Long userId) {}

  private static final String MATCH =
      """
      i.home_team=c.home_team AND i.season_year=c.season_year
      AND i.stadium_name=c.stadium_name AND i.section=c.section
      AND i.row_label=c.row_label AND i.seat_number=c.seat_number
      """;

  private void lockScope() {
    // Serialize catalog changes and allocations; ordinary holds lock only their seat rows.
    jdbc.queryForObject(
        "SELECT id FROM reservation_season_seat_lock WHERE id=1 FOR UPDATE",
        Map.of(),
        Integer.class);
  }

  @Transactional
  public List<Owner> sync(List<Identity> seats) {
    if (seats == null || seats.size() > 100000)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    lockScope();
    var params =
        new java.util.ArrayList<org.springframework.jdbc.core.namedparam.SqlParameterSource>();
    for (Identity i :
        seats.stream().sorted(java.util.Comparator.comparing(Identity::seatId)).toList()) {
      if (i.seatId() == null
          || i.gameId() == null
          || i.startsAt() == null
          || i.homeTeam() == null
          || i.stadiumName() == null
          || i.section() == null
          || i.rowLabel() == null
          || i.seatNumber() <= 0)
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid seat identity.");
      if (i.seasonYear()
              != i.startsAt().atZoneSameInstant(java.time.ZoneId.of("Asia/Seoul")).getYear()
          || i.homeTeam().isBlank()
          || i.stadiumName().isBlank()
          || i.section().isBlank()
          || i.rowLabel().isBlank()
          || !List.of("AVAILABLE", "HELD", "BOOKED", "ADMIN_HELD").contains(i.status()))
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid seat identity.");
      var p =
          new org.springframework.jdbc.core.namedparam.MapSqlParameterSource()
              .addValue("seat", i.seatId())
              .addValue("game", i.gameId())
              .addValue("team", i.homeTeam())
              .addValue("away", i.awayTeam())
              .addValue("gameStatus", i.gameStatus() == null ? "SCHEDULED" : i.gameStatus())
              .addValue("gameReason", i.gameStatusReason())
              .addValue("year", i.seasonYear())
              .addValue("starts", i.startsAt())
              .addValue("stadium", i.stadiumName())
              .addValue("section", i.section())
              .addValue("row", i.rowLabel())
              .addValue("number", i.seatNumber())
              .addValue("price", i.price())
              .addValue("status", i.status())
              .addValue("now", OffsetDateTime.now(clock));
      params.add(p);
    }
    var batch = params.toArray(org.springframework.jdbc.core.namedparam.SqlParameterSource[]::new);
    jdbc.batchUpdate(
        "INSERT INTO reservation_seat_catalog(seat_id,game_id,status,price,updated_at) VALUES (:seat,:game,:status,:price,:now) ON CONFLICT DO NOTHING",
        batch);
    jdbc.batchUpdate(
        "INSERT INTO reservation_seat_inventory(seat_id,status,updated_at) VALUES (:seat,:status,:now) ON CONFLICT DO NOTHING",
        batch);
    jdbc.batchUpdate(
        """
          INSERT INTO reservation_seat_identity(seat_id,game_id,home_team,season_year,starts_at,stadium_name,section,row_label,seat_number,source_status,away_team,game_status,game_status_reason)
          VALUES (:seat,:game,:team,:year,:starts,:stadium,:section,:row,:number,:status,:away,:gameStatus,:gameReason)
          ON CONFLICT (seat_id) DO UPDATE SET game_id=EXCLUDED.game_id,home_team=EXCLUDED.home_team,
          season_year=EXCLUDED.season_year,starts_at=EXCLUDED.starts_at,stadium_name=EXCLUDED.stadium_name,
          section=EXCLUDED.section,row_label=EXCLUDED.row_label,seat_number=EXCLUDED.seat_number,source_status=EXCLUDED.source_status,
          away_team=COALESCE(EXCLUDED.away_team,reservation_seat_identity.away_team),game_status=EXCLUDED.game_status,game_status_reason=EXCLUDED.game_status_reason
          """,
        batch);
    if (seats.isEmpty()) return List.of();
    return jdbc.query(
        "SELECT i.seat_id,c.user_id FROM reservation_seat_identity i JOIN reservation_season_seats c ON "
            + MATCH
            + " WHERE i.seat_id IN (:ids)",
        Map.of("ids", seats.stream().map(Identity::seatId).toList()),
        (rs, n) -> new Owner(rs.getLong(1), rs.getLong(2)));
  }

  @Transactional(readOnly = true)
  public FixedSeat find(Long subscriptionId, Long userId) {
    return jdbc
        .query(
            "SELECT * FROM reservation_season_seats WHERE subscription_id=:id AND user_id=:user",
            Map.of("id", subscriptionId, "user", userId),
            (rs, n) ->
                new FixedSeat(
                    rs.getLong("subscription_id"),
                    rs.getLong("user_id"),
                    rs.getString("home_team"),
                    rs.getInt("season_year"),
                    rs.getString("stadium_name"),
                    rs.getString("section"),
                    rs.getString("row_label"),
                    rs.getInt("seat_number")))
        .stream()
        .findFirst()
        .orElse(null);
  }

  @Transactional
  public FixedSeat assign(FixedSeat request) {
    if (request.subscriptionId() == null
        || request.subscriptionId() <= 0
        || request.userId() == null
        || request.userId() <= 0
        || request.seatNumber() <= 0)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid season seat request.");
    lockScope();
    var old = find(request.subscriptionId(), request.userId());
    if (old != null) {
      if (!old.equals(request))
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "이미 고정 좌석이 배정되었습니다. 좌석 변경은 관리자에게 문의해 주세요.");
      return old;
    }
    var p =
        new org.springframework.jdbc.core.namedparam.MapSqlParameterSource()
            .addValue("id", request.subscriptionId())
            .addValue("user", request.userId())
            .addValue("team", request.homeTeam())
            .addValue("year", request.seasonYear())
            .addValue("stadium", request.stadiumName())
            .addValue("section", request.section())
            .addValue("row", request.rowLabel())
            .addValue("number", request.seatNumber())
            .addValue("now", OffsetDateTime.now(clock));
    var ids =
        jdbc.queryForList(
            """
        SELECT s.seat_id FROM reservation_seat_catalog s JOIN reservation_seat_identity i ON i.seat_id=s.seat_id
        WHERE i.home_team=:team AND i.season_year=:year AND i.stadium_name=:stadium
        AND i.section=:section AND i.row_label=:row AND i.seat_number=:number AND i.starts_at>:now
        ORDER BY s.seat_id FOR UPDATE OF s
        """,
            p,
            Long.class);
    if (ids.isEmpty())
      throw new ResponseStatusException(HttpStatus.CONFLICT, "배정할 수 있는 홈경기 좌석이 없습니다.");
    p.addValue("ids", ids);
    Long sourceBlocked =
        jdbc.queryForObject(
            "SELECT count(*) FROM reservation_seat_identity WHERE seat_id IN (:ids) AND source_status<>'AVAILABLE'",
            p,
            Long.class);
    Long blocked =
        jdbc.queryForObject(
            "SELECT count(*) FROM reservation_seat_catalog WHERE seat_id IN (:ids) AND status NOT IN ('AVAILABLE','HELD')",
            p,
            Long.class);
    Long active =
        jdbc.queryForObject(
            "SELECT count(*) FROM reservations WHERE seat_id IN (:ids) AND (status='CONFIRMED' OR (status IN ('HOLDING','PAYMENT_PENDING') AND (hold_expires_at IS NULL OR hold_expires_at>:now)))",
            p,
            Long.class);
    if (blocked > 0 || active > 0 || sourceBlocked > 0)
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "대상 홈경기에 이미 예매되었거나 선점 중인 좌석이 있습니다. 다른 좌석을 선택해 주세요.");
    Long claimed =
        jdbc.queryForObject(
            "SELECT count(*) FROM reservation_season_seats WHERE home_team=:team AND season_year=:year AND stadium_name=:stadium AND section=:section AND row_label=:row AND seat_number=:number",
            p,
            Long.class);
    if (claimed > 0)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 다른 시즌권에 배정된 좌석입니다.");
    jdbc.update(
        "INSERT INTO reservation_season_seats(subscription_id,user_id,home_team,season_year,stadium_name,section,row_label,seat_number,created_at) VALUES (:id,:user,:team,:year,:stadium,:section,:row,:number,:now)",
        p);
    return request;
  }

  public void assertOrdinaryHoldAllowed(List<Long> ids) {
    var p = Map.of("ids", ids);
    Long known =
        jdbc.queryForObject(
            "SELECT count(*) FROM reservation_seat_identity WHERE seat_id IN (:ids)",
            p,
            Long.class);
    if (known != ids.size())
      throw new ResponseStatusException(HttpStatus.CONFLICT, "좌석 정보를 다시 확인해 주세요.");
    Long count =
        jdbc.queryForObject(
            "SELECT count(*) FROM reservation_seat_identity i JOIN reservation_season_seats c ON "
                + MATCH
                + " WHERE i.seat_id IN (:ids)",
            p,
            Long.class);
    if (count > 0)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "시즌권 전용 좌석은 일반 예매할 수 없습니다.");
  }
}
