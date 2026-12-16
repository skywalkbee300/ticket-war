package com.ticketwar.backend.traffic.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.traffic.dto.QueueStatusResponseDto;
import com.ticketwar.backend.traffic.dto.QueueTokenRequestDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class QueueControllerTest {

  @Mock private QueueTokenService queueTokenService;

  private QueueController controller;

  @BeforeEach
  void setUp() {
    controller =
        new QueueController(
            queueTokenService,
            org.mockito.Mockito.mock(
                com.ticketwar.backend.reservation.service.BookingAdmissionService.class));
  }

  @Test
  void issueToken_shouldReturnOkResponse() {
    QueueTokenResponseDto responseDto =
        new QueueTokenResponseDto(
            "queue-token",
            3L,
            OffsetDateTime.parse("2026-04-05T12:00:00+09:00"),
            10L,
            300,
            0L,
            0L,
            "X-Queue-Token");
    when(queueTokenService.issueToken(7L, 3L)).thenReturn(responseDto);

    ResponseEntity<QueueTokenResponseDto> response =
        controller.issueToken(7L, new QueueTokenRequestDto(3L));

    assertEquals(200, response.getStatusCode().value());
    assertEquals("queue-token", response.getBody().queueToken());
    verify(queueTokenService).issueToken(7L, 3L);
  }

  @Test
  void getStatus_shouldReturnQueueStatus() {
    QueueStatusResponseDto responseDto =
        new QueueStatusResponseDto(3L, 10L, 300, 290L, 0L, 0L, "X-Queue-Token");
    when(queueTokenService.getStatus(3L)).thenReturn(responseDto);

    ResponseEntity<QueueStatusResponseDto> response = controller.getStatus(3L);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(3L, response.getBody().gameId());
    assertEquals(10L, response.getBody().activePermits());
    verify(queueTokenService).getStatus(3L);
  }

  @Test
  void releaseSession_shouldForwardExpectedSession() {
    assertEquals(
        204, controller.releaseSession(7L, 3L, "original-session").getStatusCode().value());
    verify(queueTokenService).releaseSession(7L, 3L, "original-session");
  }

  @Test
  void releaseSession_shouldReturnNoContent() {
    ResponseEntity<Void> response = controller.releaseSession(7L, 3L, null);

    assertEquals(204, response.getStatusCode().value());
    verify(queueTokenService).releaseSession(7L, 3L);
  }
}
