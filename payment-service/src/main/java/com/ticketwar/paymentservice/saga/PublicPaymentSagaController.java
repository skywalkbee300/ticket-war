package com.ticketwar.paymentservice.saga;

import com.ticketwar.paymentservice.config.GatewayIdentityFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/admin/msa/sagas")
public class PublicPaymentSagaController {

  private static final Set<String> READ_ROLES =
      Set.of("OPS_ADMIN", "PAYMENT_ADMIN", "AUDITOR", "SUPER_ADMIN");
  private static final Set<String> WRITE_ROLES =
      Set.of("OPS_ADMIN", "PAYMENT_ADMIN", "SUPER_ADMIN");

  private final PaymentSagaStore sagaStore;
  private final PaymentSagaCoordinator coordinator;
  private final Clock clock;

  public PublicPaymentSagaController(
      PaymentSagaStore sagaStore, PaymentSagaCoordinator coordinator, Clock clock) {
    this.sagaStore = sagaStore;
    this.coordinator = coordinator;
    this.clock = clock;
  }

  @GetMapping
  public ResponseEntity<PaymentSagaListResponse> list(
      HttpServletRequest request,
      @RequestParam(required = false) PaymentSagaStatus status,
      @RequestParam(defaultValue = "50") int limit) {
    requireRole(request, READ_ROLES);
    int safeLimit = Math.max(1, Math.min(limit, 200));
    return ResponseEntity.ok(
        new PaymentSagaListResponse(
            sagaStore.findRecent(status, safeLimit), OffsetDateTime.now(clock)));
  }

  @PostMapping("/{paymentRequestId}/retry")
  public ResponseEntity<Void> retry(
      HttpServletRequest request, @PathVariable String paymentRequestId) {
    requireRole(request, WRITE_ROLES);
    coordinator.retry(paymentRequestId);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/{paymentRequestId}/compensate")
  public ResponseEntity<Void> compensate(
      HttpServletRequest request,
      @PathVariable String paymentRequestId,
      @RequestBody PaymentSagaActionRequest action) {
    requireRole(request, WRITE_ROLES);
    String reason = action == null ? null : action.reason();
    if (reason == null || reason.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Compensation reason is required.");
    }
    coordinator.compensateManually(
        paymentRequestId, reason.trim(), request.getHeader("X-Trace-Id"));
    return ResponseEntity.noContent().build();
  }

  private void requireRole(HttpServletRequest request, Set<String> allowedRoles) {
    Object role = request.getAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE);
    if (!(role instanceof String value) || !allowedRoles.contains(value)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Insufficient Saga permission.");
    }
  }
}
