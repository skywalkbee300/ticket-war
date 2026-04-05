package com.ticketwar.backend.ticket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.ticket.config.TicketQrProperties;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TicketQrCodecTest {

  private TicketQrCodec ticketQrCodec;

  @BeforeEach
  void setUp() {
    TicketQrProperties properties = new TicketQrProperties();
    properties.setSecret("test-ticket-qr-secret-key");
    ticketQrCodec = new TicketQrCodec(properties);
  }

  @Test
  void encodeAndDecode_shouldRoundTrip() {
    TicketQrCodec.TicketQrPayload payload =
        new TicketQrCodec.TicketQrPayload(1, "tk_test_1", "nonce_1");

    String token = ticketQrCodec.encode(payload);
    TicketQrCodec.TicketQrPayload decoded = ticketQrCodec.decodeAndValidate(token);

    assertEquals(1, decoded.version());
    assertEquals("tk_test_1", decoded.ticketNumber());
    assertEquals("nonce_1", decoded.qrNonce());
  }

  @Test
  void decodeAndValidate_shouldThrowWhenSignatureTampered() {
    TicketQrCodec.TicketQrPayload payload =
        new TicketQrCodec.TicketQrPayload(1, "tk_test_2", "nonce_2");
    String token = ticketQrCodec.encode(payload);
    String tampered = token + "abc";

    BusinessException exception =
        assertThrows(BusinessException.class, () -> ticketQrCodec.decodeAndValidate(tampered));

    assertEquals(TicketErrorCode.TICKET_QR_INVALID, exception.getErrorCode());
  }
}
