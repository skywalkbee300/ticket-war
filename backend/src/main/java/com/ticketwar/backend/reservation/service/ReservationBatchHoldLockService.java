package com.ticketwar.backend.reservation.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class ReservationBatchHoldLockService {

  private static final Logger log = LoggerFactory.getLogger(ReservationBatchHoldLockService.class);
  private static final String LOCK_KEY_PREFIX = "reservation:hold:lock:";

  private static final DefaultRedisScript<Long> ACQUIRE_LOCKS_SCRIPT =
      new DefaultRedisScript<>(
          """
          local ttl = tonumber(ARGV[1])
          local token = ARGV[2]
          for _, key in ipairs(KEYS) do
            if redis.call('exists', key) == 1 then
              return 0
            end
          end
          for _, key in ipairs(KEYS) do
            redis.call('set', key, token, 'EX', ttl)
          end
          return 1
          """,
          Long.class);

  private static final DefaultRedisScript<Long> RELEASE_LOCKS_SCRIPT =
      new DefaultRedisScript<>(
          """
          local token = ARGV[1]
          for _, key in ipairs(KEYS) do
            if redis.call('get', key) == token then
              redis.call('del', key)
            end
          end
          return 1
          """,
          Long.class);

  private final StringRedisTemplate redisTemplate;
  private final ReservationProperties reservationProperties;

  public ReservationBatchHoldLockService(
      StringRedisTemplate redisTemplate, ReservationProperties reservationProperties) {
    this.redisTemplate = redisTemplate;
    this.reservationProperties = reservationProperties;
  }

  public ReservationBatchHoldLockHandle acquireAllOrThrow(Long gameId, List<Long> seatIds) {
    if (gameId == null || seatIds == null || seatIds.isEmpty()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    List<String> lockKeys =
        seatIds.stream().distinct().sorted().map(seatId -> toLockKey(gameId, seatId)).toList();
    long lockSeconds = Math.max(1, reservationProperties.getBatchHoldLockSeconds());
    String token = UUID.randomUUID().toString().replace("-", "");

    try {
      Long acquired =
          redisTemplate.execute(ACQUIRE_LOCKS_SCRIPT, lockKeys, String.valueOf(lockSeconds), token);
      if (acquired == null || acquired != 1L) {
        throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
      }
      return new ReservationBatchHoldLockHandle(token, lockKeys);
    } catch (BusinessException exception) {
      throw exception;
    } catch (RuntimeException exception) {
      throw new BusinessException(ReservationErrorCode.HOLD_CONCURRENCY_GUARD_UNAVAILABLE);
    }
  }

  public void release(ReservationBatchHoldLockHandle lockHandle) {
    if (lockHandle == null || lockHandle.lockKeys().isEmpty()) {
      return;
    }

    try {
      redisTemplate.execute(RELEASE_LOCKS_SCRIPT, lockHandle.lockKeys(), lockHandle.token());
    } catch (RuntimeException exception) {
      log.warn(
          "Failed to release reservation batch locks: keys={}, message={}",
          lockHandle.lockKeys(),
          exception.getMessage());
    }
  }

  private String toLockKey(Long gameId, Long seatId) {
    return LOCK_KEY_PREFIX + gameId + ":" + seatId;
  }
}
