package com.ticketwar.backend.supportinquiry.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryAnswerRequestDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryItemResponseDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryListResponseDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryStatusUpdateRequestDto;
import com.ticketwar.backend.supportinquiry.service.SupportInquiryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/support/inquiries")
public class AdminSupportInquiryController {

  private final SupportInquiryService supportInquiryService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminSupportInquiryController(
      SupportInquiryService supportInquiryService,
      AdminAuthorizationService adminAuthorizationService) {
    this.supportInquiryService = supportInquiryService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  public ResponseEntity<SupportInquiryListResponseDto> search(
      Authentication authentication,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String type,
      @RequestParam(required = false) String keyword,
      @RequestParam(defaultValue = "50") int size) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(supportInquiryService.searchAdmin(status, type, keyword, size));
  }

  @PostMapping("/{inquiryId}/answer")
  public ResponseEntity<SupportInquiryItemResponseDto> answer(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long inquiryId,
      @Valid @RequestBody SupportInquiryAnswerRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN);
    return ResponseEntity.ok(
        supportInquiryService.answer(adminId, authentication, inquiryId, request));
  }

  @PatchMapping("/{inquiryId}/status")
  public ResponseEntity<SupportInquiryItemResponseDto> updateStatus(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long inquiryId,
      @Valid @RequestBody SupportInquiryStatusUpdateRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN);
    return ResponseEntity.ok(
        supportInquiryService.updateStatus(adminId, authentication, inquiryId, request));
  }
}
