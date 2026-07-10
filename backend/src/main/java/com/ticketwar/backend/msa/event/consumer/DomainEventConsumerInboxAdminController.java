package com.ticketwar.backend.msa.event.consumer;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.msa.event.consumer.dto.DomainEventConsumerInboxListResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/msa-events/inbox")
public class DomainEventConsumerInboxAdminController {

  private final DomainEventConsumerInboxQueryService inboxQueryService;
  private final AdminAuthorizationService adminAuthorizationService;

  public DomainEventConsumerInboxAdminController(
      DomainEventConsumerInboxQueryService inboxQueryService,
      AdminAuthorizationService adminAuthorizationService) {
    this.inboxQueryService = inboxQueryService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  public ResponseEntity<DomainEventConsumerInboxListResponseDto> search(
      Authentication authentication,
      @RequestParam(required = false) DomainEventConsumerInboxStatus status,
      @RequestParam(required = false) String consumerName,
      @RequestParam(required = false) String eventType,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    adminAuthorizationService.requireAny(authentication, Role.AUDITOR, Role.OPS_ADMIN);
    return ResponseEntity.ok(inboxQueryService.search(status, consumerName, eventType, page, size));
  }
}
