package com.ticketwar.backend.integration.ticketservice;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import com.ticketwar.backend.ticket.service.TicketCheckInRuntimePort;
import com.ticketwar.backend.ticket.service.TicketService;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class TicketCheckInRuntimeAdapter implements TicketCheckInRuntimePort {

  private final MsaRuntimeProperties msaRuntimeProperties;
  private final TicketService localTicketService;
  private final ExternalTicketServiceClient externalTicketServiceClient;

  public TicketCheckInRuntimeAdapter(
      MsaRuntimeProperties msaRuntimeProperties,
      TicketService localTicketService,
      ExternalTicketServiceClient externalTicketServiceClient) {
    this.msaRuntimeProperties = msaRuntimeProperties;
    this.localTicketService = localTicketService;
    this.externalTicketServiceClient = externalTicketServiceClient;
  }

  @Override
  public TicketVerifyResponseDto verifyAndCheckIn(Long adminId, String qrToken, String gate) {
    if (!msaRuntimeProperties.isTicketEnabled()) {
      return localTicketService.verifyAndCheckIn(adminId, qrToken, gate);
    }
    try {
      ExternalTicketVerifyResponse response =
          externalTicketServiceClient.verifyAndCheckIn(
              new ExternalTicketVerifyRequest(qrToken, adminId, gate));
      if (response == null) {
        throw new BusinessException(
            CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE,
            "ticket-service verify returned empty response");
      }
      if (response.errorCode() != null) {
        throw mapErrorCode(response.errorCode());
      }
      return new TicketVerifyResponseDto(
          response.ticketNumber(),
          response.verified(),
          response.status(),
          response.gameId(),
          response.seatId(),
          response.gate(),
          response.checkedInAt());
    } catch (BusinessException exception) {
      throw exception;
    } catch (RestClientException exception) {
      throw new BusinessException(
          CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE,
          "ticket-service verify failed: " + exception.getMessage());
    }
  }

  private BusinessException mapErrorCode(String errorCode) {
    return switch (errorCode) {
      case "TICKET_NOT_FOUND" -> new BusinessException(TicketErrorCode.TICKET_NOT_FOUND);
      case "TICKET_CANCELLED" -> new BusinessException(TicketErrorCode.TICKET_CANCELLED);
      case "TICKET_ALREADY_CHECKED_IN" ->
          new BusinessException(TicketErrorCode.TICKET_ALREADY_CHECKED_IN);
      case "TICKET_QR_INVALID" -> new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
      case "COMMON_UNAUTHORIZED" -> new BusinessException(CommonErrorCode.UNAUTHORIZED);
      default ->
          new BusinessException(
              CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE,
              "ticket-service verify rejected: " + errorCode);
    };
  }
}
