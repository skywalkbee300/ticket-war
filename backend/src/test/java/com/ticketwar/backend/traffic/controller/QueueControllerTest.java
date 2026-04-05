package com.ticketwar.backend.traffic.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    controller = new QueueController(queueTokenService);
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
            "X-Queue-Token");
    when(queueTokenService.issueToken(7L, 3L)).thenReturn(responseDto);

    ResponseEntity<QueueTokenResponseDto> response =
        controller.issueToken(7L, new QueueTokenRequestDto(3L));

    assertEquals(200, response.getStatusCode().value());
    assertEquals("queue-token", response.getBody().queueToken());
    verify(queueTokenService).issueToken(7L, 3L);
  }
}
