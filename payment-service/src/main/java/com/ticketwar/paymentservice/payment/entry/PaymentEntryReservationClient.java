package com.ticketwar.paymentservice.payment.entry;

import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class PaymentEntryReservationClient {

  private static final String BASE_PATH = "/internal/reservations/payment-entry";

  private final PaymentEntryReservationClientProperties properties;
  private final RestClient restClient;

  public PaymentEntryReservationClient(
      PaymentEntryReservationClientProperties properties, RestClient.Builder restClientBuilder) {
    this.properties = properties;
    this.restClient = restClientBuilder.baseUrl(properties.getBaseUrl()).build();
  }

  public ReservationPrepareResponse prepare(ReservationPrepareRequest request) {
    try {
      return restClient
          .post()
          .uri(BASE_PATH + "/prepare")
          .headers(this::addHeaders)
          .body(request)
          .retrieve()
          .body(ReservationPrepareResponse.class);
    } catch (RestClientResponseException exception) {
      throw downstreamFailure(exception);
    } catch (RestClientException exception) {
      throw unavailable(exception);
    }
  }

  public ReservationBatchPrepareResponse prepareBatch(ReservationBatchPrepareRequest request) {
    try {
      return restClient
          .post()
          .uri(BASE_PATH + "/prepare/batch")
          .headers(this::addHeaders)
          .body(request)
          .retrieve()
          .body(ReservationBatchPrepareResponse.class);
    } catch (RestClientResponseException exception) {
      throw downstreamFailure(exception);
    } catch (RestClientException exception) {
      throw unavailable(exception);
    }
  }

  public ReservationPrepareResponse get(Long userId, Long reservationId) {
    try {
      return restClient
          .get()
          .uri(BASE_PATH + "/{reservationId}?userId={userId}", reservationId, userId)
          .headers(this::addHeaders)
          .retrieve()
          .body(ReservationPrepareResponse.class);
    } catch (RestClientResponseException exception) {
      throw downstreamFailure(exception);
    } catch (RestClientException exception) {
      throw unavailable(exception);
    }
  }

  public ReservationBatchPrepareResponse prepareHeldBatch(ReservationBatchPrepareRequest request) {
    try {
      return restClient
          .post()
          .uri(BASE_PATH + "/prepare/held/batch")
          .headers(this::addHeaders)
          .body(request)
          .retrieve()
          .body(ReservationBatchPrepareResponse.class);
    } catch (RestClientResponseException exception) {
      throw downstreamFailure(exception);
    } catch (RestClientException exception) {
      throw unavailable(exception);
    }
  }

  public void release(Long userId, List<Long> reservationIds) {
    if (reservationIds == null || reservationIds.isEmpty()) {
      return;
    }
    try {
      restClient
          .post()
          .uri(BASE_PATH + "/release")
          .headers(this::addHeaders)
          .body(new ReservationReleaseRequest(userId, reservationIds))
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException exception) {
      throw downstreamFailure(exception);
    } catch (RestClientException exception) {
      throw unavailable(exception);
    }
  }

  private void addHeaders(HttpHeaders headers) {
    if (!properties.getToken().isBlank()) {
      headers.set(properties.getTokenHeader(), properties.getToken());
    }
    String traceId = MDC.get("traceId");
    if (traceId != null && !traceId.isBlank()) {
      headers.set("X-Trace-Id", traceId);
    }
  }

  private ResponseStatusException downstreamFailure(RestClientResponseException exception) {
    return new ResponseStatusException(
        exception.getStatusCode(), "Reservation payment-entry preparation failed.", exception);
  }

  private ResponseStatusException unavailable(RestClientException exception) {
    return new ResponseStatusException(
        org.springframework.http.HttpStatus.BAD_GATEWAY,
        "Reservation payment-entry service is unavailable.",
        exception);
  }

  public record ReservationPrepareRequest(
      Long userId,
      Long gameId,
      Long seatId,
      Integer expectedAmount,
      String ticketType,
      String promotionCode,
      String deliveryMethod) {}

  public record ReservationPrepareItem(
      Long seatId,
      Integer expectedAmount,
      String ticketType,
      String promotionCode,
      String deliveryMethod,
      Long reservationId) {
    public ReservationPrepareItem(
        Long seatId,
        Integer expectedAmount,
        String ticketType,
        String promotionCode,
        String deliveryMethod) {
      this(seatId, expectedAmount, ticketType, promotionCode, deliveryMethod, null);
    }
  }

  public record ReservationBatchPrepareRequest(
      Long userId, Long gameId, List<ReservationPrepareItem> items) {}

  public record ReservationBatchPrepareResponse(List<ReservationPrepareResponse> reservations) {}

  public record ReservationReleaseRequest(Long userId, List<Long> reservationIds) {}

  public record ReservationPrepareResponse(
      Long reservationId,
      Long userId,
      Long gameId,
      Long seatId,
      Integer priceSnapshot,
      String reservationStatus,
      String seatStatus,
      OffsetDateTime holdExpiresAt,
      String bookingChannel,
      String bookingAudienceType,
      String ticketType,
      String deliveryMethod,
      OffsetDateTime refundableUntil,
      boolean settlementClosed) {}
}
