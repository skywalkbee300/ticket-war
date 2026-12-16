package com.ticketwar.reservationservice.reservation.service;

import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReservationHoldLockService {

  private static final DefaultRedisScript<Long> ACQUIRE_SCRIPT =
      new DefaultRedisScript<>(
          """
          for _, key in ipairs(KEYS) do
            local current = redis.call('GET', key)
            if current and current ~= ARGV[1] then
              return 0
            end
          end
          for _, key in ipairs(KEYS) do
            if redis.call('EXISTS', key) == 0 then
              redis.call('SET', key, ARGV[1], 'EX', ARGV[2])
            end
          end
          return 1
          """,
          Long.class);

  private static final DefaultRedisScript<Long> RELEASE_SCRIPT =
      new DefaultRedisScript<>(
          """
          local released = 0
          for _, key in ipairs(KEYS) do
            if redis.call('GET', key) == ARGV[1] then
              redis.call('DEL', key)
              released = released + 1
            end
          end
          return released
          """,
          Long.class);

  private final StringRedisTemplate redisTemplate;

  public ReservationHoldLockService(StringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  public void acquireOrThrow(List<Long> seatIds, Long userId, long ttlSeconds) {
    List<String> keys = seatIds.stream().map(this::key).toList();
    Long acquired =
        redisTemplate.execute(
            ACQUIRE_SCRIPT, keys, String.valueOf(userId), String.valueOf(Math.max(1, ttlSeconds)));
    if (!Long.valueOf(1L).equals(acquired)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Seat is already held.");
    }
  }

  public void release(List<Long> seatIds, Long userId) {
    if (seatIds == null || seatIds.isEmpty()) {
      return;
    }
    redisTemplate.execute(
        RELEASE_SCRIPT, seatIds.stream().map(this::key).toList(), String.valueOf(userId));
  }

  public String key(Long seatId) {
    return "reservation:hold:seat:" + seatId;
  }
}
