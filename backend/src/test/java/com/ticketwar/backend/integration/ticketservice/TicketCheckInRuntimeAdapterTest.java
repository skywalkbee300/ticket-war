package com.ticketwar.backend.integration.ticketservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.service.TicketService;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TicketCheckInRuntimeAdapterTest {

  private MsaRuntimeProperties properties;
  private TicketService localTicketService;
  private ExternalTicketServiceClient externalTicketServiceClient;
  private TicketCheckInRuntimeAdapter adapter;

  @BeforeEach
  void setUp() {
    properties = new MsaRuntimeProperties();
    localTicketService = mock(TicketService.class);
    externalTicketServiceClient = mock(ExternalTicketServiceClient.class);
    adapter =
        new TicketCheckInRuntimeAdapter(
            properties, localTicketService, externalTicketServiceClient);
  }

  @Test
  void verifyAndCheckIn_shouldUseLocalServiceWhenTicketCutoverIsDisabled() {
    TicketVerifyResponseDto localResponse = response();
    when(localTicketService.verifyAndCheckIn(99L, "qr-token", "GATE-A")).thenReturn(localResponse);

    TicketVerifyResponseDto result = adapter.verifyAndCheckIn(99L, "qr-token", "GATE-A");

    assertThat(result).isSameAs(localResponse);
    verify(externalTicketServiceClient, never()).verifyAndCheckIn(any());
  }

  @Test
  void verifyAndCheckIn_shouldUseTicketServiceWhenCutoverIsEnabled() {
    properties.setTicketEnabled(true);
    when(externalTicketServiceClient.verifyAndCheckIn(any()))
        .thenReturn(
            new ExternalTicketVerifyResponse(
                "TW-1",
                true,
                "CHECKED_IN",
                40L,
                50L,
                "GATE-A",
                OffsetDateTime.parse("2026-07-13T10:00:00+09:00"),
                null));

    TicketVerifyResponseDto result = adapter.verifyAndCheckIn(99L, "qr-token", "GATE-A");

    assertThat(result.ticketNumber()).isEqualTo("TW-1");
    assertThat(result.status()).isEqualTo("CHECKED_IN");
    verify(localTicketService, never()).verifyAndCheckIn(any(), any(), any());
    verify(externalTicketServiceClient)
        .verifyAndCheckIn(new ExternalTicketVerifyRequest("qr-token", 99L, "GATE-A"));
  }

  @Test
  void verifyAndCheckIn_shouldMapStableTicketServiceErrorCode() {
    properties.setTicketEnabled(true);
    when(externalTicketServiceClient.verifyAndCheckIn(any()))
        .thenReturn(
            new ExternalTicketVerifyResponse(
                null, false, null, null, null, null, null, "TICKET_CANCELLED"));

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> adapter.verifyAndCheckIn(99L, "qr-token", "GATE-A"))
        .isInstanceOf(com.ticketwar.backend.global.exception.BusinessException.class)
        .satisfies(
            throwable ->
                assertThat(
                        ((com.ticketwar.backend.global.exception.BusinessException) throwable)
                            .getErrorCode())
                    .isEqualTo(
                        com.ticketwar.backend.ticket.exception.TicketErrorCode.TICKET_CANCELLED));
  }

  private TicketVerifyResponseDto response() {
    return new TicketVerifyResponseDto(
        "TW-1",
        true,
        "CHECKED_IN",
        40L,
        50L,
        "GATE-A",
        OffsetDateTime.parse("2026-07-13T10:00:00+09:00"));
  }
}
