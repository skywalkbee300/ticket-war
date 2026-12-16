package com.ticketwar.backend.integration.reservationservice;

import com.ticketwar.backend.game.service.SeatOccupancyPort;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class SeatOccupancyRuntimeAdapter implements SeatOccupancyPort {
  private final MsaRuntimeProperties properties;
  private final ExternalReservationServiceClient client;

  public SeatOccupancyRuntimeAdapter(
      MsaRuntimeProperties properties, ExternalReservationServiceClient client) {
    this.properties = properties;
    this.client = client;
  }

  public Optional<Map<Long, Occupancy>> find(Long gameId, Long userId) {
    if (!properties.isReservationEnabled()) return Optional.empty();
    try {
      var rows = client.getSeatOccupancy(gameId, userId);
      if (rows == null) throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
      var result = new java.util.HashMap<Long, Occupancy>();
      for (var row : rows) {
        if (row == null
            || row.seatId() == null
            || row.status() == null
            || result.put(row.seatId(), row) != null)
          throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
      }
      return Optional.of(Map.copyOf(result));
    } catch (RestClientException e) {
      throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    }
  }
}
