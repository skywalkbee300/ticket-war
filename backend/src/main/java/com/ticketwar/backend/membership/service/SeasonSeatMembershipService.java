package com.ticketwar.backend.membership.service;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.game.service.SeasonSeatProtectionPort;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationServiceClient;
import com.ticketwar.backend.integration.reservationservice.SeasonSeatContract;
import com.ticketwar.backend.membership.dto.MembershipSubscriptionResponseDto;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

@Service
@Transactional(readOnly = true)
public class SeasonSeatMembershipService {
  private final MembershipService memberships;
  private final GameRepository games;
  private final SeatRepository seats;
  private final SeasonSeatProtectionPort protection;
  private final ExternalReservationServiceClient client;
  private final MsaRuntimeProperties runtime;
  private final Clock clock;
  private final EntityManager entityManager;

  public SeasonSeatMembershipService(
      MembershipService memberships,
      GameRepository games,
      SeatRepository seats,
      SeasonSeatProtectionPort protection,
      ExternalReservationServiceClient client,
      MsaRuntimeProperties runtime,
      Clock clock,
      EntityManager entityManager) {
    this.memberships = memberships;
    this.games = games;
    this.seats = seats;
    this.protection = protection;
    this.client = client;
    this.runtime = runtime;
    this.clock = clock;
    this.entityManager = entityManager;
  }

  public record Option(
      Long seatId, String section, String rowLabel, int seatNumber, boolean available) {}

  public record Options(
      Long referenceGameId,
      String stadiumName,
      SeasonSeatContract.FixedSeat fixedSeat,
      List<Option> seats) {}

  private MembershipSubscriptionResponseDto entitlement(Long user, String code) {
    if (!runtime.isReservationEnabled())
      throw new BusinessException(
          CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE, "고정 좌석 배정은 예약 서비스 모드에서만 가능합니다.");
    return memberships.getMyMemberships(user).memberships().stream()
        .filter(
            m ->
                m.planCode().equals(code)
                    && m.planCode().endsWith("_SEASON_TICKET_MEMBERSHIP")
                    && m.teamName() != null)
        .findFirst()
        .orElseThrow(() -> new BusinessException(SeasonSeatErrorCode.MEMBERSHIP_REQUIRED));
  }

  private List<Game> upcoming(MembershipSubscriptionResponseDto m) {
    var now = OffsetDateTime.now(clock);
    return games.findAllByOrderByStartsAtAsc().stream()
        .filter(
            g ->
                g.getHomeTeam().equals(m.teamName())
                    && MembershipSeason.yearOf(g.getStartsAt()) == m.seasonYear()
                    && g.getStartsAt().isAfter(now)
                    && !"CANCELED".equals(g.getStatus().name()))
        .toList();
  }

  private Map<Long, Long> sync(List<Game> targets) {
    return protection.syncAndFindOwners(
        targets.isEmpty()
            ? List.of()
            : seats.findAllByGameIds(targets.stream().map(Game::getId).toList()));
  }

  public Options options(Long user, String code) {
    var m = entitlement(user, code);
    try {
      var current = client.seasonSeat(m.id(), user);
      if (current == null)
        throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
      if (current.fixedSeat() != null)
        return new Options(null, current.fixedSeat().stadiumName(), current.fixedSeat(), List.of());
      var targets = upcoming(m);
      if (targets.isEmpty()) return new Options(null, null, current.fixedSeat(), List.of());
      var owners = sync(targets);
      Game game = targets.getFirst();
      return new Options(
          game.getId(),
          game.getStadiumName(),
          current.fixedSeat(),
          seats.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(game.getId()).stream()
              .map(
                  s ->
                      new Option(
                          s.getId(),
                          s.getSection(),
                          s.getRowLabel(),
                          s.getSeatNumber(),
                          s.getStatus() == SeatStatus.AVAILABLE && !owners.containsKey(s.getId())))
              .toList());
    } catch (RestClientException e) {
      throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    }
  }

  @Transactional
  public SeasonSeatContract.Assignment assign(Long user, String code, Long seatId) {
    var m = entitlement(user, code);
    Seat seat =
        seats.findById(seatId).orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    var targets = upcoming(m);
    if (targets.stream().noneMatch(g -> g.getId().equals(seat.getGame().getId())))
      throw new BusinessException(SeasonSeatErrorCode.INVALID_SEAT);
    try {
      var request =
          new SeasonSeatContract.FixedSeat(
              m.id(),
              user,
              m.teamName(),
              m.seasonYear(),
              seat.getGame().getStadiumName(),
              seat.getSection(),
              seat.getRowLabel(),
              seat.getSeatNumber());
      var existing = client.seasonSeat(m.id(), user);
      if (existing == null)
        throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
      if (existing.fixedSeat() != null) {
        if (!existing.fixedSeat().equals(request))
          throw new BusinessException(SeasonSeatErrorCode.CONFLICT);
        return existing;
      }
      var matching =
          seats.lockSeasonSeatTargets(
              targets.stream().map(Game::getId).toList(),
              request.stadiumName(),
              request.section(),
              request.rowLabel(),
              request.seatNumber());
      if (matching.stream().noneMatch(s -> s.getId().equals(seatId)))
        throw new BusinessException(SeasonSeatErrorCode.INVALID_SEAT);
      // The reference seat was loaded before acquiring the locks; refresh its source status.
      entityManager.refresh(seat);
      if (matching.stream().anyMatch(s -> s.getStatus() != SeatStatus.AVAILABLE))
        throw new BusinessException(SeasonSeatErrorCode.CONFLICT);
      protection.syncAndFindOwners(matching);
      var result = client.assignSeasonSeat(request);
      if (result == null || result.fixedSeat() == null)
        throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
      return result;
    } catch (org.springframework.web.client.RestClientResponseException e) {
      if (e.getStatusCode().value() == 409)
        throw new BusinessException(SeasonSeatErrorCode.CONFLICT);
      throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    } catch (RestClientException e) {
      throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    }
  }
}
