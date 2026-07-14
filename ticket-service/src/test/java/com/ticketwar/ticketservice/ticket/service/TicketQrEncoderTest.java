package com.ticketwar.ticketservice.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.ticketservice.ticket.config.TicketQrProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class TicketQrEncoderTest {

  private TicketQrEncoder encoder;

  @BeforeEach
  void setUp() {
    TicketQrProperties properties = new TicketQrProperties();
    properties.setSecret("test-ticket-qr-secret");
    encoder = new TicketQrEncoder(properties, new ObjectMapper());
  }

  @Test
  void decodeAndValidate_shouldRestoreSignedPayload() {
    String token = encoder.encode("TW-1", "nonce-1");

    TicketQrEncoder.TicketQrPayload payload = encoder.decodeAndValidate(token);

    assertThat(payload.version()).isEqualTo(1);
    assertThat(payload.ticketNumber()).isEqualTo("TW-1");
    assertThat(payload.qrNonce()).isEqualTo("nonce-1");
  }

  @Test
  void decodeAndValidate_shouldRejectTamperedSignature() {
    String token = encoder.encode("TW-1", "nonce-1");
    String tampered = token.substring(0, token.length() - 1) + "A";

    assertThatThrownBy(() -> encoder.decodeAndValidate(tampered))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(400));
  }
}
