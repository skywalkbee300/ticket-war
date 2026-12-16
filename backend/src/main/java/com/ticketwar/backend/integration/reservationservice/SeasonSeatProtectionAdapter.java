package com.ticketwar.backend.integration.reservationservice;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.service.SeasonSeatProtectionPort;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.membership.service.MembershipSeason;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class SeasonSeatProtectionAdapter implements SeasonSeatProtectionPort {
  private final ExternalReservationServiceClient client;

  public SeasonSeatProtectionAdapter(ExternalReservationServiceClient client) {
    this.client = client;
  }

  public Map<Long, Long> syncAndFindOwners(List<Seat> seats) {
    if (seats.isEmpty()) return Map.of();
    var owners = new java.util.HashMap<Long, Long>();
    try {
      for (int start = 0; start < seats.size(); start += 500) {
        var chunk = seats.subList(start, Math.min(start + 500, seats.size()));
        var result =
            client.syncSeasonCatalog(
                new SeasonSeatContract.Catalog(
                    chunk.stream()
                        .map(
                            s ->
                                new SeasonSeatContract.Identity(
                                    s.getId(),
                                    s.getGame().getId(),
                                    s.getGame().getHomeTeam(),
                                    MembershipSeason.yearOf(s.getGame().getStartsAt()),
                                    s.getGame().getStartsAt(),
                                    s.getGame().getStadiumName(),
                                    s.getSection(),
                                    s.getRowLabel(),
                                    s.getSeatNumber(),
                                    s.getPrice(),
                                    s.getStatus().name(),
                                    s.getGame().getAwayTeam(),
                                    s.getGame().getStatus().name(),
                                    s.getGame().getStatusReason()))
                        .toList()));
        if (result == null)
          throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
        for (var owner : result) owners.put(owner.seatId(), owner.userId());
      }
      return Map.copyOf(owners);
    } catch (RestClientException e) {
      throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    }
  }
}
