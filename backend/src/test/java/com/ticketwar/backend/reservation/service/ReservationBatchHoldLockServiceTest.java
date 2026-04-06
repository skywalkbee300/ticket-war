package com.ticketwar.backend.reservation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

@ExtendWith(MockitoExtension.class)
class ReservationBatchHoldLockServiceTest {

  @Mock private StringRedisTemplate redisTemplate;

  private ReservationBatchHoldLockService lockService;

  @BeforeEach
  void setUp() {
    ReservationProperties reservationProperties = new ReservationProperties();
    reservationProperties.setBatchHoldLockSeconds(7);
    lockService = new ReservationBatchHoldLockService(redisTemplate, reservationProperties);
  }

  @Test
  void acquireAllOrThrow_shouldReturnHandle_whenLuaAcquireSucceeds() {
    when(redisTemplate.execute(any(), anyList(), eq("7"), any())).thenReturn(1L);

    ReservationBatchHoldLockHandle handle = lockService.acquireAllOrThrow(1L, List.of(102L, 101L));

    assertEquals(2, handle.lockKeys().size());
    assertEquals("reservation:hold:lock:1:101", handle.lockKeys().get(0));
    assertEquals("reservation:hold:lock:1:102", handle.lockKeys().get(1));
  }

  @Test
  void acquireAllOrThrow_shouldThrowSeatAlreadyHeld_whenLuaAcquireFails() {
    when(redisTemplate.execute(any(), anyList(), eq("7"), any())).thenReturn(0L);

    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> lockService.acquireAllOrThrow(1L, List.of(101L, 102L)));

    assertEquals(ReservationErrorCode.SEAT_ALREADY_HELD, exception.getErrorCode());
  }

  @Test
  void release_shouldExecuteLuaScript() {
    ReservationBatchHoldLockHandle handle =
        new ReservationBatchHoldLockHandle(
            "token-1", List.of("reservation:hold:lock:1:101", "reservation:hold:lock:1:102"));

    lockService.release(handle);

    verify(redisTemplate).execute(any(), eq(handle.lockKeys()), eq("token-1"));
  }
}
